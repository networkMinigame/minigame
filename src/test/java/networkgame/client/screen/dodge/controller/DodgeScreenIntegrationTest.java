package networkgame.client.screen.dodge.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.awt.image.BufferedImage;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import networkgame.client.assets.CatAssets;
import networkgame.client.assets.ClientAssets;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.assets.ResourceImages;
import networkgame.client.audio.RecordingAudio;
import networkgame.client.controller.ClientFrontController;
import networkgame.client.controller.ScreenController;
import networkgame.client.controller.ScreenRouter;
import networkgame.client.network.Client;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.client.screen.dodge.view.DodgeView;
import networkgame.client.screen.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.screen.loading.controller.LoadingController;
import networkgame.client.screen.loading.view.TutorialView;
import networkgame.client.screen.lobby.controller.LobbyController;
import networkgame.client.screen.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.screen.result.controller.ResultController;
import networkgame.client.screen.train.controller.TrainController;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.game.dodge.DodgeMatch;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.util.Utf8LineReader;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DodgeScreenIntegrationTest {
    private static ClientAssets clientAssets;
    private static final ServerMsg.Start START = new ServerMsg.Start(
            List.of(new GamePlayerInfo(0, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
    private final List<Peer> peers = new ArrayList<>();
    private ServerSocket serverSocket;

    @BeforeAll
    static void loadAssets() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "실제 TCP 연결과 Swing 창을 사용하는 테스트입니다.");
        clientAssets = new ClientAssets(
                CatAssets.load(),
                LobbyAssetLoader.load(),
                DodgeAssetLoader.load(),
                TrainAssets.load(),
                QuitDialogAssets.load(),
                ResourceImages.read("map/loading-noticeboard.png"),
                Map.of(
                        MiniGameType.DODGE, ResourceImages.read("tutorial/dodge-tutorial.png"),
                        MiniGameType.TRAIN, ResourceImages.read("tutorial/train-tutorial.png")));
    }

    // static 필드는 클래스가 끝나도 남아서, 큰 그림을 다음 테스트 클래스까지 들고 가지 않게 놓아 준다.
    @AfterAll
    static void releaseAssets() {
        clientAssets = null;
    }

    @BeforeEach
    void connectTwoClients() throws Exception {
        serverSocket = new ServerSocket(0, 2, InetAddress.getLoopbackAddress());
        connectClient("Dong9");
        connectClient("박지호");
    }

    private void connectClient(String name) throws Exception {
        Client client = new Client(serverSocket.getInetAddress().getHostAddress(), serverSocket.getLocalPort());
        Socket socket = serverSocket.accept();
        socket.setSoTimeout(3000);
        JFrame[] window = new JFrame[1];
        ScreenRouter[] screenRouters = new ScreenRouter[1];
        AtomicLong clock = new AtomicLong();
        RecordingAudio audio = new RecordingAudio();
        SwingUtilities.invokeAndWait(() -> {
            window[0] = new JFrame();
            LobbyController lobby = new LobbyController(
                    clientAssets.lobbyAssets(),
                    clientAssets.catAssets(),
                    LobbyWalkArea.standard(),
                    client::send,
                    audio.player()::play);
            EnumMap<MiniGameType, Supplier<ScreenController>> gameFactories = new EnumMap<>(MiniGameType.class);
            gameFactories.put(
                    MiniGameType.DODGE,
                    () -> new DodgeController(
                            clientAssets.dodgeAssets(),
                            (character, direction) -> clientAssets.catAssets().sprite(character, direction, false, 0),
                            client::send,
                            lobby.localPlayerId(),
                            audio.player()::play));
            gameFactories.put(
                    MiniGameType.TRAIN,
                    () -> new TrainController(
                            clientAssets.trainAssets(),
                            clientAssets.catAssets()::sprite,
                            lobby.localPlayerId(),
                            client::send,
                            audio.player()::play));
            ScreenRouter screenRouter = new ScreenRouter(
                    lobby,
                    () -> new LoadingController(
                            clientAssets.loadingBackground(), clientAssets.tutorialImagesByGameType(), clock::get),
                    gameFactories,
                    client::send,
                    result -> new ResultController(result, clientAssets.catAssets()::frontFacingSprite),
                    audio.player());
            screenRouters[0] = screenRouter;
            new ClientFrontController(
                            window[0],
                            client,
                            new ClientMsg.Join(name, 0),
                            screenRouter,
                            clientAssets.quitDialogAssets(),
                            () -> {})
                    .start();
        });
        Peer peer = new Peer(
                client, socket, new Utf8LineReader(socket.getInputStream()), window[0], audio, screenRouters[0], clock);
        int id = peers.size();
        peers.add(peer);
        assertThat(MessageCodec.decodeClient(peer.utf8LineReader().readLine())).isEqualTo(new ClientMsg.Join(name, 0));
        // 입장 후 첫 입력 타이머가 보내는 로비 좌표까지 읽은 뒤 경기 메시지를 검증한다.
        send(peer, new ServerMsg.Welcome(id, List.of(new PlayerInfo(id, name, 0, 836, 470, Direction.DOWN))));
        assertThat(MessageCodec.decodeClient(peer.utf8LineReader().readLine()))
                .isEqualTo(new ClientMsg.Move(836, 470, Direction.DOWN));
    }

    @AfterEach
    void closeClients() throws Exception {
        try {
            for (Peer peer : peers) {
                SwingUtilities.invokeAndWait(peer.clientFrame()::dispose);
                peer.client().close();
                peer.socket().close();
            }
        } finally {
            if (serverSocket != null) serverSocket.close();
        }
    }

    @Test
    @DisplayName("두 클라이언트가 돌진과 열차를 이어서 플레이해도 각자 피격과 승리 소리만 듣는다")
    void separatesPlayerSoundsAcrossBothGames() throws Exception {
        // given
        prepareScreens();
        var hit = new ServerMsg.GameMoveState(List.of(
                new GamePlayerState(0, 1.5, 1.5, Direction.DOWN, 2, true),
                new GamePlayerState(1, 3.5, 3.5, Direction.DOWN, 3, false)));
        var dodgeResult = new ServerMsg.GameResult(
                MiniGameType.DODGE, List.of(new GameStanding(1, "박지호", 0, 1), new GameStanding(0, "Dong9", 2, 2)));
        var trainResult = new ServerMsg.GameResult(
                MiniGameType.TRAIN, List.of(new GameStanding(0, "Dong9", 2, 1), new GameStanding(1, "박지호", 0, 2)));

        // when
        for (Peer peer : peers) {
            deliver(peer, START, hit, hit, dodgeResult);
            deliver(peer, new ServerMsg.LoadGame(2, MiniGameType.TRAIN));
            deliver(peer, START, trainResult, trainResult, new ServerMsg.LobbyReturned(List.of()));
        }

        // then
        assertThat(peers.getFirst().recordingAudio().events())
                .filteredOn(event -> event.startsWith("play "))
                .containsExactly(
                        "play START", "play HIT", "play TRAIN_DOOR", "play START", "play TIME_UP", "play VICTORY");
        assertThat(peers.getLast().recordingAudio().events())
                .filteredOn(event -> event.startsWith("play "))
                .containsExactly("play START", "play VICTORY", "play TRAIN_DOOR", "play START", "play TIME_UP");
        for (Peer peer : peers) assertThat(peer.recordingAudio().events()).endsWith("loop BLUE_HOUR_BAKERY");
    }

    @Test
    @DisplayName("열차 카운트 입력은 누른 창에서만 울리고 다른 창의 음소거는 독립적이다")
    void keepsTrainCountAndMuteLocal() throws Exception {
        // given
        for (Peer peer : peers) {
            deliver(peer, new ServerMsg.LoadGame(1, MiniGameType.TRAIN));
            deliver(peer, START);
        }

        // when
        Peer active = pressUpInFocusedWindow();
        Peer other = peers.getFirst().equals(active) ? peers.getLast() : peers.getFirst();
        ClientMsg message;
        do {
            message = MessageCodec.decodeClient(active.utf8LineReader().readLine());
        } while (message instanceof ClientMsg.GameMoveInput);
        SwingUtilities.invokeAndWait(other.recordingAudio().player()::toggleMute);
        var result = new ServerMsg.GameResult(
                MiniGameType.TRAIN, List.of(new GameStanding(0, "Dong9", 2, 1), new GameStanding(1, "박지호", 0, 2)));
        for (Peer peer : peers) deliver(peer, result);

        // then
        assertThat(message).isEqualTo(new ClientMsg.TrainCount(1));
        assertThat(active.recordingAudio().events()).containsOnlyOnce("play TRAIN_COUNT_UP");
        assertThat(active.recordingAudio().events()).containsOnlyOnce("play TIME_UP");
        assertThat(other.recordingAudio().events())
                .doesNotContain("play TRAIN_COUNT_UP", "play TIME_UP", "play VICTORY");
    }

    @ParameterizedTest
    @CsvSource({"1000,650", "650,950", "1500,500"})
    @DisplayName("두 TCP 클라이언트가 START의 닉네임 색상 좌표를 같은 화면으로 표시한다")
    void rendersSameMatchOnBothClients(int width, int height) throws Exception {
        // given
        prepareScreens();

        // when
        for (Peer peer : peers) deliver(peer, START);

        // then
        for (Peer peer : peers) {
            SwingUtilities.invokeAndWait(
                    () -> assertThat(peer.clientFrame().getContentPane()).isInstanceOf(DodgeView.class));
        }
        assertThat(render(peers.get(0), width, height)).isEqualTo(render(peers.get(1), width, height));
    }

    @Test
    @DisplayName("START 직후 LEFT를 받아도 중복 START가 퇴장한 참가자를 복원하지 않는다")
    void doesNotRestoreDepartedPlayerOnDuplicateStart() throws Exception {
        // given
        prepareScreens();
        for (Peer peer : peers) deliver(peer, START, new ServerMsg.Left(1));
        int[] before = render(peers.getFirst(), 1000, 650);

        // when
        for (Peer peer : peers) deliver(peer, START);

        // then
        assertThat(render(peers.getFirst(), 1000, 650)).isEqualTo(before);
        assertThat(render(peers.get(1), 1000, 650)).isEqualTo(before);
    }

    @Test
    @DisplayName("경기 화면에서 창을 닫으면 두 TCP 연결과 Reader Writer가 종료된다")
    void closesConnectionsAndNetworkThreadsInGame() throws Exception {
        // given
        prepareScreens();
        for (Peer peer : peers) deliver(peer, START);
        List<Thread> networkThreads = Thread.getAllStackTraces().entrySet().stream()
                .filter(entry -> Arrays.stream(entry.getValue())
                        .anyMatch(frame -> frame.getClassName().startsWith("networkgame.client.network.")))
                .map(Map.Entry::getKey)
                .toList();

        // when
        for (Peer peer : peers) SwingUtilities.invokeAndWait(peer.clientFrame()::dispose);
        for (Thread thread : networkThreads) thread.join(3000);

        // then
        for (Peer peer : peers) assertThat(peer.utf8LineReader().readLine()).isNull();
        assertThat(networkThreads).hasSize(4).allMatch(thread -> !thread.isAlive());
    }

    @Test
    @DisplayName("포커스를 가진 경기 창만 방향을 전송하고 포커스를 잃으면 빈 입력을 보낸다")
    void stopsFocusedClientOnFocusLoss() throws Exception {
        // given
        prepareScreens();
        for (Peer peer : peers) deliver(peer, START);

        // when
        Peer active = pressUpInFocusedWindow();
        Peer other = peers.getFirst().equals(active) ? peers.getLast() : peers.getFirst();
        ClientMsg move = MessageCodec.decodeClient(active.utf8LineReader().readLine());
        SwingUtilities.invokeAndWait(() -> {
            WindowEvent lost = new WindowEvent(active.clientFrame(), WindowEvent.WINDOW_LOST_FOCUS);
            for (WindowFocusListener listener : active.clientFrame().getWindowFocusListeners()) {
                listener.windowLostFocus(lost);
            }
        });
        ClientMsg stop = MessageCodec.decodeClient(active.utf8LineReader().readLine());
        List<ClientMsg> otherMessages = deliver(other);

        // then
        assertThat(move).isEqualTo(new ClientMsg.GameMoveInput(Set.of(Direction.UP)));
        assertThat(stop).isEqualTo(new ClientMsg.GameMoveInput(Set.of()));
        assertThat(otherMessages).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("한 창에서 보낸 방향을 서버 경기 모델이 계산하면 모든 TCP 참가자 화면에 같은 이동이 보인다")
    void rendersServerMovementOnAllClients(int count) throws Exception {
        // given
        List<PlayerInfo> players = new ArrayList<>();
        for (int id = 0; id < count; id++) {
            String name = List.of("Dong9", "박지호", "모카", "구름").get(id);
            if (id >= peers.size()) connectClient(name);
            players.add(new PlayerInfo(id, name, id, 0, 0, Direction.DOWN));
        }
        DodgeMatch match = new DodgeMatch(players);
        prepareScreens();
        List<GamePlayerInfo> startPositions = match.startingPlayers();
        for (Peer peer : peers) deliver(peer, new ServerMsg.Start(startPositions));

        // when
        Peer active = pressUpInFocusedWindow();
        ClientMsg.GameMoveInput input = (ClientMsg.GameMoveInput)
                MessageCodec.decodeClient(active.utf8LineReader().readLine());
        match.setPressedDirections(peers.indexOf(active), input.pressedDirections());
        match.updateGame(250);
        ServerMsg.GameMoveState movement = new ServerMsg.GameMoveState(match.playerMoveStates());
        for (Peer peer : peers) deliver(peer, movement);

        // then
        int playerId = peers.indexOf(active);
        assertThat(movement.players().get(playerId).y())
                .isLessThan(startPositions.get(playerId).y());
        int[] expected = renderServerPositions(match);
        for (Peer peer : peers) {
            assertThat(Arrays.equals(render(peer, 1000, 650), expected))
                    .as("참가자 %d의 화면이 서버 위치와 방향을 반영하는지", peers.indexOf(peer))
                    .isTrue();
        }
    }

    private static int[] renderServerPositions(DodgeMatch match) throws Exception {
        // 클라이언트의 메시지 처리 경로를 거치지 않고 서버 모델에서 기대 화면을 만든다.
        List<DodgePlayer> players = match.participants().stream()
                .map(p -> new DodgePlayer(
                        p.playerId(),
                        p.name(),
                        p.character(),
                        p.position().x(),
                        p.position().y(),
                        p.facingDirection()))
                .toList();
        return render(
                () -> new DodgeView(
                        () -> players,
                        List::of,
                        clientAssets.dodgeAssets(),
                        (character, direction) -> clientAssets.catAssets().sprite(character, direction, false, 0)),
                1000,
                650);
    }

    private Peer pressUpInFocusedWindow() throws Exception {
        FutureTask<Peer> pressUp = new FutureTask<>(() -> {
            Peer active = peers.stream()
                    .filter(peer -> peer.clientFrame().isFocused())
                    .findFirst()
                    .orElseThrow();
            KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .dispatchEvent(new KeyEvent(
                            active.clientFrame(), KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
            return active;
        });
        SwingUtilities.invokeAndWait(pressUp);
        return pressUp.get();
    }

    private void prepareScreens() throws Exception {
        for (Peer peer : peers) {
            assertThat(deliver(peer, new ServerMsg.LoadGame(1, MiniGameType.DODGE)))
                    .isEmpty();
            SwingUtilities.invokeAndWait(() -> {
                peer.clock().addAndGet(TimeUnit.MILLISECONDS.toNanos(LoadingTiming.MIN_LOADING_MILLIS));
                peer.screenRouter().updateFrame(Set.of(), List.of());
                assertThat(peer.clientFrame().getContentPane().getComponents())
                        .anyMatch(view -> view instanceof TutorialView && view.isVisible());
                peer.clock().addAndGet(TimeUnit.MILLISECONDS.toNanos(LoadingTiming.TUTORIAL_DISPLAY_MILLIS));
                peer.screenRouter().updateFrame(Set.of(), List.of());
            });
            assertThat(MessageCodec.decodeClient(peer.utf8LineReader().readLine()))
                    .isEqualTo(new ClientMsg.LoadComplete(1));
        }
    }

    private static List<ClientMsg> deliver(Peer peer, ServerMsg... messages) throws Exception {
        for (ServerMsg message : messages) send(peer, message);
        send(peer, new ServerMsg.Ping(1));
        List<ClientMsg> replies = readUntilPong(peer);
        SwingUtilities.invokeAndWait(() -> {});
        send(peer, new ServerMsg.Ping(2));
        replies.addAll(readUntilPong(peer));
        return replies;
    }

    private static void send(Peer peer, ServerMsg message) throws Exception {
        peer.socket().getOutputStream().write((MessageCodec.encode(message) + "\n").getBytes(StandardCharsets.UTF_8));
        peer.socket().getOutputStream().flush();
    }

    private static List<ClientMsg> readUntilPong(Peer peer) throws Exception {
        List<ClientMsg> replies = new ArrayList<>();
        while (true) {
            ClientMsg reply = MessageCodec.decodeClient(peer.utf8LineReader().readLine());
            if (reply instanceof ClientMsg.Pong) return replies;
            replies.add(reply);
        }
    }

    private static int[] render(Peer peer, int width, int height) throws Exception {
        return render(peer.clientFrame()::getContentPane, width, height);
    }

    private static int[] render(Supplier<Component> screen, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        SwingUtilities.invokeAndWait(() -> {
            Component view = screen.get();
            view.setSize(width, height);
            Graphics2D graphics = image.createGraphics();
            try {
                view.paint(graphics);
            } finally {
                graphics.dispose();
            }
        });
        return image.getRGB(0, 0, width, height, null, 0, width);
    }

    private record Peer(
            Client client,
            Socket socket,
            Utf8LineReader utf8LineReader,
            JFrame clientFrame,
            RecordingAudio recordingAudio,
            ScreenRouter screenRouter,
            AtomicLong clock) {}
}
