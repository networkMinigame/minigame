package networkgame.client.screen.dodge.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import networkgame.client.network.Client;
import networkgame.client.screen.dodge.controller.DodgeController;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.screen.dodge.view.assets.DodgeHealthTestAssets;
import networkgame.game.dodge.DodgeMatch;
import networkgame.game.dodge.DogCharge;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Session에 넣은 서버 상태가 TCP를 거쳐 두 DodgeController의 화면에 같은 값으로 그려지는지 확인한다. */
class DodgeHealthSyncTest {
    private static final int SIZE = 600;
    private static final int SAFE_ID = 7;
    private static final int HIT_ID = 9;
    private static final int STARTING_LIVES = 3;
    private static final int LIVES_AFTER_HIT = 2;
    private static final int WAVE_SEED = 19;
    private static final int MOVE_LEFT_MILLIS = 250;
    private static final int DOUBLE_CONTACT_MILLIS = 1740;
    private static final int INVULNERABLE_MILLIS = 1000;
    private static final double CONTACT_DISTANCE = 0.6;
    private static final List<PlayerInfo> PLAYERS = List.of(
            new PlayerInfo(SAFE_ID, "구름", 0, 0, 0, Direction.DOWN),
            new PlayerInfo(HIT_ID, "모카", 1, 0, 0, Direction.DOWN));
    private static final BufferedImage NORMAL = solidImage(Color.GREEN);
    private static final DodgeAssets ASSETS =
            DodgeHealthTestAssets.withoutDogSprites(solidImage(Color.GRAY), solidImage(Color.RED));
    private final SessionManager sessions = new SessionManager();
    private final List<Peer> peers = new ArrayList<>();
    private DodgeMatch match;

    @BeforeEach
    void connectTwoClients() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, PLAYERS.size(), InetAddress.getLoopbackAddress())) {
            listener.setSoTimeout(5000);
            for (PlayerInfo player : PLAYERS) {
                connectClient(listener, player.id());
            }
        }
        createMatchAndStartClientScreens();
    }

    private void connectClient(ServerSocket listener, int playerId) throws IOException {
        Client client = new Client(listener.getInetAddress().getHostAddress(), listener.getLocalPort());
        try {
            Session session = new Session(listener.accept(), playerId, sessions);
            Peer peer = new Peer(client, session);
            peers.add(peer);
            session.start();
            client.start(peer.received::add);
        } catch (IOException | RuntimeException failure) {
            client.close();
            throw failure;
        }
    }

    @AfterEach
    void closeConnections() {
        for (Peer peer : peers) {
            peer.client.close();
            peer.session.close();
        }
    }

    private void createMatchAndStartClientScreens() throws Exception {
        match = new DodgeMatch(PLAYERS, new Random(WAVE_SEED));
        for (Peer peer : peers) {
            SwingUtilities.invokeAndWait(() ->
                    peer.controller = new DodgeController(ASSETS, (character, direction) -> NORMAL, peer.client::send));
            peer.deliver(new ServerMsg.Start(match.startingPlayers()));
        }
    }

    @Test
    @DisplayName("두 강아지에 동시에 닿으면 목숨 하나만 차감하고 두 화면에 같은 상태를 표시한다")
    void synchronizesSingleLifeLossFromTwoDogs() throws Exception {
        // given: 첫 돌진에서 2번 열과 3번 열 사이에 선다.
        match.setPressedDirections(HIT_ID, Set.of(Direction.LEFT));
        match.updateGame(MOVE_LEFT_MILLIS);
        match.setPressedDirections(HIT_ID, Set.of());

        // when
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS - MOVE_LEFT_MILLIS);

        // then
        assertTwoChargingDogsTouchHitPlayer();
        assertServerHealthAndMatchingDisplays(LIVES_AFTER_HIT, true);
    }

    @ParameterizedTest
    @CsvSource({"-1, true", "0, false", "1, false"})
    @DisplayName("무적 만료 직전·정각·직후의 상태를 두 화면에 동일하게 반영한다")
    void synchronizesInvulnerabilityAtExpiry(long offsetMillis, boolean expectedInvulnerable) throws Exception {
        // given
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS);
        assertServerHealthAndMatchingDisplays(LIVES_AFTER_HIT, true);

        // when
        advanceAndBroadcast(INVULNERABLE_MILLIS + offsetMillis);

        // then
        assertServerHealthAndMatchingDisplays(LIVES_AFTER_HIT, expectedInvulnerable);
    }

    @Test
    @DisplayName("한 클라이언트만 같은 메시지를 다시 받고 화면을 더 그려도 목숨과 무적 상태는 유지된다")
    void ignoresDuplicateSnapshotsAndExtraFrames() throws Exception {
        // given
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS);
        List<GamePlayerState> before = match.playerMoveStates();
        Peer repeated = peers.getLast();
        BufferedImage beforeDuplicate = repeated.render();

        // when
        BufferedImage afterExtraFrame = repeated.render();
        repeated.deliver(new ServerMsg.GameMoveState(before));
        BufferedImage afterDuplicate = repeated.render();

        // then
        assertSameFrame(beforeDuplicate, afterExtraFrame);
        assertSameFrame(beforeDuplicate, afterDuplicate);
        assertThat(match.playerMoveStates()).isEqualTo(before);
        assertServerHealthAndMatchingDisplays(LIVES_AFTER_HIT, true);
    }

    @Test
    @DisplayName("퇴장 메시지를 받으면 패널·이름표·캐릭터가 바로 사라진다")
    void removesDepartedPlayerFromScreen() throws Exception {
        // given
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS);
        assertServerHealthAndMatchingDisplays(LIVES_AFTER_HIT, true);
        Peer remaining = peers.getFirst();

        // when
        deliverDepartureTo(remaining);

        // then
        assertSameFrame(renderRemainingPlayerOnly(), remaining.render());
    }

    @Test
    @DisplayName("퇴장 전 상태가 뒤늦게 도착해도 퇴장한 참가자가 화면에 돌아오지 않는다")
    void ignoresStaleSnapshotAfterDeparture() throws Exception {
        // given
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS);
        Peer remaining = peers.getFirst();
        ServerMsg.GameMoveState stale = new ServerMsg.GameMoveState(match.playerMoveStates());
        deliverDepartureTo(remaining);

        // when
        remaining.deliver(stale);

        // then
        assertSameFrame(renderRemainingPlayerOnly(), remaining.render());
    }

    @Test
    @DisplayName("퇴장 후 최신 상태를 받아도 남은 참가자만 화면에 보인다")
    void appliesLatestSnapshotAfterDeparture() throws Exception {
        // given
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS);
        Peer remaining = peers.getFirst();
        deliverDepartureTo(remaining);

        // when
        remaining.deliver(new ServerMsg.GameMoveState(match.playerMoveStates()));

        // then
        assertSameFrame(renderRemainingPlayerOnly(), remaining.render());
    }

    private void deliverDepartureTo(Peer remaining) throws Exception {
        match.removeParticipant(HIT_ID);
        remaining.deliver(new ServerMsg.Left(HIT_ID));
    }

    @Test
    @DisplayName("새 경기에서 같은 ID도 첫 상태 메시지 전부터 목숨 세 개와 기본 자세로 시작한다")
    void resetsHealthBeforeFirstSnapshotOfNewMatch() throws Exception {
        // given
        advanceAndBroadcast(DOUBLE_CONTACT_MILLIS);
        assertServerHealthAndMatchingDisplays(LIVES_AFTER_HIT, true);

        // when
        createMatchAndStartClientScreens();

        // then
        assertServerHealthAndMatchingDisplays(STARTING_LIVES, false);
        broadcastSnapshot();
        assertServerHealthAndMatchingDisplays(STARTING_LIVES, false);
    }

    private void advanceAndBroadcast(long elapsedMillis) throws Exception {
        match.updateGame(elapsedMillis);
        broadcastSnapshot();
    }

    private void broadcastSnapshot() throws Exception {
        ServerMsg.GameMoveState snapshot = new ServerMsg.GameMoveState(match.playerMoveStates());
        for (Peer peer : peers) peer.deliver(snapshot);
    }

    private void assertTwoChargingDogsTouchHitPlayer() {
        GamePlayerState player = playerState(HIT_ID);
        assertThat(match.dogCharges())
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.CHARGING)
                .filteredOn(dog -> Math.hypot(
                                dog.position().x() - player.x(), dog.position().y() - player.y())
                        <= CONTACT_DISTANCE)
                .hasSize(2);
    }

    private GamePlayerState playerState(int id) {
        return match.playerMoveStates().stream()
                .filter(player -> player.id() == id)
                .findFirst()
                .orElseThrow();
    }

    private void assertServerHealthAndMatchingDisplays(int expectedLives, boolean expectedInvulnerable)
            throws Exception {
        assertThat(match.playerMoveStates()).extracting(GamePlayerState::id).containsExactlyInAnyOrder(SAFE_ID, HIT_ID);
        assertServerHealth(SAFE_ID, STARTING_LIVES, false);
        assertServerHealth(HIT_ID, expectedLives, expectedInvulnerable);
        for (Peer peer : peers) {
            BufferedImage frame = peer.render();
            for (PlayerInfo player : PLAYERS) {
                GamePlayerState state = playerState(player.id());
                assertLifeCircles(frame, state, player.character());
                assertPlayerPose(frame, state);
            }
        }
    }

    private void assertServerHealth(int id, int lives, boolean invulnerable) {
        GamePlayerState state = playerState(id);
        assertThat(state.lives()).as("참가자 %d 서버 목숨", id).isEqualTo(lives);
        assertThat(state.invulnerable()).as("참가자 %d 서버 무적", id).isEqualTo(invulnerable);
    }

    /** 퇴장 처리 경로를 거치지 않은 새 화면에 남은 참가자만 그려 비교 기준으로 사용한다. */
    private BufferedImage renderRemainingPlayerOnly() throws Exception {
        ServerMsg.Start start = new ServerMsg.Start(match.startingPlayers());
        ServerMsg.GameMoveState snapshot = new ServerMsg.GameMoveState(match.playerMoveStates());
        BufferedImage frame = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        SwingUtilities.invokeAndWait(() -> {
            DodgeController reference = new DodgeController(ASSETS, (character, direction) -> NORMAL, ignored -> {});
            reference.handleServerMessage(start);
            reference.handleServerMessage(snapshot);
            paintFrame(reference, frame);
        });
        return frame;
    }

    private static void assertSameFrame(BufferedImage expected, BufferedImage actual) {
        int[] reference = expected.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
        int[] rendered = actual.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
        assertThat(Arrays.mismatch(reference, rendered)).as("처음으로 다른 픽셀의 인덱스").isEqualTo(-1);
    }

    private static DodgeLivesPanel panelFor(GamePlayerState state, int character) {
        DodgePlayer player = new DodgePlayer(state.id(), "", character, state.x(), state.y(), state.direction());
        return DodgeLivesPanel.layout(List.of(player), SIZE, SIZE).getFirst();
    }

    private static void assertLifeCircles(BufferedImage frame, GamePlayerState state, int character) {
        DodgeLivesPanel panel = panelFor(state, character);
        for (int i = 0; i < STARTING_LIVES; i++) {
            int x = panel.circleX(i) + panel.diameter() / 2;
            int y = (int) panel.bounds().getCenterY();
            Color expected = i < state.lives() ? Color.WHITE : Color.BLACK;
            assertThat(frame.getRGB(x, y)).as("참가자 %d 목숨 %d", state.id(), i + 1).isEqualTo(expected.getRGB());
        }
    }

    private static void assertPlayerPose(BufferedImage frame, GamePlayerState state) {
        DodgeViewport viewport = DodgeViewport.fitToWindow(SIZE, SIZE, 1, 1);
        int x = (int) Math.round(viewport.toScreenX(state.x()));
        int y = (int) Math.round(viewport.toScreenY(state.y()));
        Color pose = state.invulnerable() ? Color.RED : Color.GREEN;
        assertThat(frame.getRGB(x, y)).as("참가자 %d 무적 표시", state.id()).isEqualTo(pose.getRGB());
    }

    private static BufferedImage solidImage(Color color) {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, color.getRGB());
        return image;
    }

    private static void paintFrame(DodgeController controller, BufferedImage frame) {
        controller.updateFrame(Set.of());
        controller.view().setSize(SIZE, SIZE);
        Graphics2D canvas = frame.createGraphics();
        try {
            controller.view().paint(canvas);
        } finally {
            canvas.dispose();
        }
    }

    private static final class Peer {
        private final Client client;
        private final Session session;
        private final BlockingQueue<ServerMsg> received = new LinkedBlockingQueue<>();
        private DodgeController controller;

        Peer(Client client, Session session) {
            this.client = client;
            this.session = session;
        }

        void deliver(ServerMsg message) throws Exception {
            session.send(message);
            ServerMsg decoded = received.poll(5, TimeUnit.SECONDS);
            assertThat(decoded).isEqualTo(message);
            SwingUtilities.invokeAndWait(() -> controller.handleServerMessage(decoded));
        }

        BufferedImage render() throws Exception {
            BufferedImage frame = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
            SwingUtilities.invokeAndWait(() -> paintFrame(controller, frame));
            return frame;
        }
    }
}
