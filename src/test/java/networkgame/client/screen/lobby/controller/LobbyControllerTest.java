package networkgame.client.screen.lobby.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.BorderLayout;
import java.awt.Image;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.client.assets.CatAssets;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.screen.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyControllerTest {
    private static final List<PlayerInfo> TWO_PLAYERS = List.of(
            new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN), new PlayerInfo(1, "구름", 1, 956, 470, Direction.DOWN));

    private static LobbyAssets lobbyAssets;
    private static CatAssets catAssets;
    private LobbyController lobbyController;
    private JButton readyButton;
    private JButton startButton;
    private final List<Effect> playedEffects = new ArrayList<>();
    private final List<ClientMsg> sentMessages = new ArrayList<>();

    @BeforeAll
    static void loadAssets() throws IOException {
        lobbyAssets = LobbyAssetLoader.load();
        catAssets = CatAssets.load();
    }

    // static 필드는 클래스가 끝나도 남아서, 큰 그림을 다음 테스트 클래스까지 들고 가지 않게 놓아 준다.
    @AfterAll
    static void releaseAssets() {
        lobbyAssets = null;
        catAssets = null;
    }

    @BeforeEach
    void createLobby() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            lobbyController = new LobbyController(
                    lobbyAssets, catAssets, LobbyWalkArea.standard(), sentMessages::add, playedEffects::add);
            JPanel content = (JPanel) lobbyController.view();
            JPanel lobby = (JPanel) ((BorderLayout) content.getLayout()).getLayoutComponent(BorderLayout.CENTER);
            JPanel south = (JPanel) ((BorderLayout) lobby.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
            readyButton = (JButton) south.getComponent(0);
            startButton = (JButton) south.getComponent(1);
        });
    }

    @Test
    @DisplayName("준비를 요청해도 서버의 내 준비 상태가 그대로면 클릭음만 난다")
    void playsOnlyClickUntilReadyChanges() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));

        // when
        SwingUtilities.invokeAndWait(() -> readyButton.doClick(0));
        receive(new ServerMsg.ReadyState(0, List.of(0)));

        // then
        assertThat(playedEffects).containsExactly(Effect.WOOD_CLICK);
    }

    @Test
    @DisplayName("서버가 내 준비와 취소를 확정할 때마다 한 번씩만 울린다")
    void playsReadyAndCancelOncePerChange() throws Exception {
        // given
        var cancelled = new ServerMsg.ReadyState(0, List.of(0));
        var ready = new ServerMsg.ReadyState(0, List.of(0, 1));
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), cancelled);

        // when
        receive(ready, ready, cancelled, cancelled);

        // then
        assertThat(playedEffects).containsExactly(Effect.READY, Effect.CANCEL_READY);
    }

    @Test
    @DisplayName("최초 준비 동기화와 다른 참가자의 준비 변경은 조용히 반영한다")
    void skipsInitialAndOtherPlayersReadyChanges() throws Exception {
        // given
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS));

        // when
        receive(new ServerMsg.ReadyState(0, List.of(0)), new ServerMsg.ReadyState(0, List.of(0, 1)));

        // then
        assertThat(playedEffects).isEmpty();
    }

    @Test
    @DisplayName("비활성 시작 버튼은 소리를 내지 않고 활성화 후 누르면 한 번 울린다")
    void clicksOnlyEnabledStartButton() throws Exception {
        // given
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));

        // when
        SwingUtilities.invokeAndWait(() -> startButton.doClick(0));
        receive(new ServerMsg.ReadyState(0, List.of(0, 1)));
        SwingUtilities.invokeAndWait(() -> startButton.doClick(0));

        // then
        assertThat(playedEffects).containsExactly(Effect.WOOD_CLICK);
    }

    @Test
    @DisplayName("READY_STATE를 받기 전에는 버튼을 보이지 않는다")
    void hidesButtonsBeforeReadyState() throws Exception {
        // when
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS));

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(readyButton.isVisible()).isFalse();
            assertThat(startButton.isVisible()).isFalse();
        });
    }

    @Test
    @DisplayName("방장 화면에서 전원 준비 후 게임 시작을 누르면 시작 요청을 보낸다")
    void sendsStartRequestFromHost() throws Exception {
        // given
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0, 1)));

        // when
        SwingUtilities.invokeAndWait(startButton::doClick);

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.StartRequest());
    }

    @Test
    @DisplayName("방장 화면이라도 준비하지 않은 참가자가 있으면 게임 시작을 누를 수 없다")
    void disablesStartBeforeAllReady() throws Exception {
        // when
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(readyButton.isVisible()).isFalse();
            assertThat(startButton.isVisible()).isTrue();
            assertThat(startButton.isEnabled()).isFalse();
        });
    }

    @Test
    @DisplayName("참가자 화면에서 준비를 누르면 준비 요청을 보낸다")
    void sendsReadyFromGuest() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));

        // when
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Ready(true));
    }

    @Test
    @DisplayName("내 준비가 반영되면 준비 버튼이 눌린 그림으로 남는다")
    void keepsReadyButtonPressedWhileReady() throws Exception {
        // when
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0, 1)));

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(iconImage(readyButton))
                    .isSameAs(lobbyAssets.readyButton().pressed());
            assertThat(startButton.isVisible()).isFalse();
        });
    }

    @Test
    @DisplayName("준비 버튼을 누르면 서버 응답 전에도 눌린 그림을 유지한다")
    void holdsPressedImageUntilReadyState() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));

        // when
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(iconImage(readyButton))
                    .isSameAs(lobbyAssets.readyButton().pressed());
            assertThat(((ImageIcon) readyButton.getRolloverIcon()).getImage())
                    .isSameAs(lobbyAssets.readyButton().pressed());
        });
    }

    @Test
    @DisplayName("준비한 상태에서 준비 버튼을 다시 누르면 준비 해제 요청을 보낸다")
    void sendsCancelReadyAfterReady() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0, 1)));

        // when
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Ready(false));
    }

    @Test
    @DisplayName("응답 전에 준비 버튼을 다시 누르면 준비 해제 요청을 보낸다")
    void sendsCancelReadyBeforeReadyState() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // when
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Ready(true), new ClientMsg.Ready(false));
    }

    @Test
    @DisplayName("앞선 요청의 READY_STATE를 받은 뒤 다시 누르면 마지막으로 보낸 값의 반대를 보낸다")
    void togglesFromLastSentReadyAfterEarlierReadyState() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));
        SwingUtilities.invokeAndWait(readyButton::doClick);
        SwingUtilities.invokeAndWait(readyButton::doClick);
        receive(new ServerMsg.ReadyState(0, List.of(0, 1)));

        // when
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // then
        assertThat(sentMessages)
                .containsExactly(new ClientMsg.Ready(true), new ClientMsg.Ready(false), new ClientMsg.Ready(true));
    }

    @Test
    @DisplayName("방장이 나가면 다음 입장자 화면에 게임 시작 버튼이 보인다")
    void movesStartButtonToNextHost() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));

        // when
        receive(new ServerMsg.Left(0), new ServerMsg.ReadyState(1, List.of(1)));

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(readyButton.isVisible()).isFalse();
            assertThat(startButton.isVisible()).isTrue();
            assertThat(startButton.isEnabled()).isFalse();
        });
    }

    @Test
    @DisplayName("비활성화한 뒤에는 READY_STATE를 받아도 버튼을 다시 보이지 않는다")
    void keepsButtonsHiddenAfterDeactivated() throws Exception {
        // given
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0, 1)));
        SwingUtilities.invokeAndWait(lobbyController::deactivate);

        // when
        receive(new ServerMsg.ReadyState(0, List.of(0, 1)));

        // then
        SwingUtilities.invokeAndWait(() -> assertThat(startButton.isVisible()).isFalse());
    }

    @Test
    @DisplayName("로딩 취소로 돌아온 뒤 READY_STATE를 받으면 버튼을 다시 보인다")
    void showsButtonsAgainAfterLoadingCancelled() throws Exception {
        // given
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0, 1)));
        SwingUtilities.invokeAndWait(lobbyController::deactivate);

        // when
        receive(new ServerMsg.LoadingCancelled(1), new ServerMsg.ReadyState(0, List.of(0)));

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(lobbyController.windowTitle()).isEqualTo("미니게임 · 로비");
            assertThat(startButton.isVisible()).isTrue();
            assertThat(startButton.isEnabled()).isFalse();
        });
    }

    @Test
    @DisplayName("준비한 참가자가 로딩 취소로 돌아온 뒤 준비 버튼을 누르면 준비 요청을 보낸다")
    void sendsReadyAfterLoadingCancelledResetsReady() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0)));
        SwingUtilities.invokeAndWait(readyButton::doClick);
        receive(new ServerMsg.ReadyState(0, List.of(0, 1)));
        SwingUtilities.invokeAndWait(lobbyController::deactivate);
        receive(new ServerMsg.LoadingCancelled(1), new ServerMsg.ReadyState(0, List.of(0)));

        // when
        SwingUtilities.invokeAndWait(readyButton::doClick);

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Ready(true), new ClientMsg.Ready(true));
    }

    @Test
    @DisplayName("로비를 비활성화하면 버튼을 모두 숨긴다")
    void hidesButtonsWhenDeactivated() throws Exception {
        // given
        receive(new ServerMsg.Welcome(0, TWO_PLAYERS), new ServerMsg.ReadyState(0, List.of(0, 1)));

        // when
        SwingUtilities.invokeAndWait(lobbyController::deactivate);

        // then
        SwingUtilities.invokeAndWait(() -> {
            assertThat(readyButton.isVisible()).isFalse();
            assertThat(startButton.isVisible()).isFalse();
        });
    }

    @Test
    @DisplayName("WELCOME으로 받은 내 플레이어 ID를 경기 화면 생성에 쓸 수 있게 돌려준다")
    void returnsLocalPlayerIdAfterWelcome() throws Exception {
        // given
        receive(new ServerMsg.Welcome(1, TWO_PLAYERS));

        // when
        AtomicInteger localPlayerId = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> localPlayerId.set(lobbyController.localPlayerId()));

        // then
        assertThat(localPlayerId).hasValue(1);
    }

    @Test
    @DisplayName("결과 뒤 돌아오면 서버가 보낸 명단으로 갱신한다")
    void resetsPlayersAfterReturningFromResult() throws Exception {
        // given
        PlayerInfo localPlayer = TWO_PLAYERS.getFirst();
        PlayerInfo replacement = new PlayerInfo(2, "나비", 2, 956, 470, Direction.DOWN);
        receive(new ServerMsg.Welcome(localPlayer.id(), TWO_PLAYERS));
        SwingUtilities.invokeAndWait(lobbyController::deactivate);

        // when
        receive(
                new ServerMsg.LobbyReturned(List.of(localPlayer, replacement)),
                new ServerMsg.ReadyState(localPlayer.id(), List.of(localPlayer.id(), replacement.id())));

        // then
        SwingUtilities.invokeAndWait(() -> assertThat(startButton.isEnabled()).isTrue());
    }

    @Test
    @DisplayName("결과 뒤 돌아오면 마지막으로 전송한 위치에서도 이동 전송을 재개한다")
    void resumesMovementAfterReturningFromResult() throws Exception {
        // given
        PlayerInfo localPlayer = TWO_PLAYERS.getFirst();
        ClientMsg.Move lobbyPosition = new ClientMsg.Move(localPlayer.x(), localPlayer.y(), localPlayer.direction());
        receive(new ServerMsg.Welcome(localPlayer.id(), TWO_PLAYERS));
        SwingUtilities.invokeAndWait(() -> {
            lobbyController.sendPendingInput(Set.of());
            lobbyController.deactivate();
        });
        sentMessages.clear();

        // when
        receive(new ServerMsg.LobbyReturned(TWO_PLAYERS));
        SwingUtilities.invokeAndWait(() -> lobbyController.sendPendingInput(Set.of()));

        // then
        assertThat(sentMessages).containsExactly(lobbyPosition);
    }

    @Test
    @DisplayName("로딩 취소 뒤 멈춰 있어도 마지막 위치를 한 번만 다시 보낸다")
    void resendsPositionOnceAfterCancellation() throws Exception {
        // given
        PlayerInfo local = TWO_PLAYERS.getFirst();
        receive(new ServerMsg.Welcome(local.id(), TWO_PLAYERS));
        SwingUtilities.invokeAndWait(() -> {
            lobbyController.sendPendingInput(Set.of());
            lobbyController.deactivate();
        });
        sentMessages.clear();

        // when
        receive(new ServerMsg.LoadingCancelled(1));
        SwingUtilities.invokeAndWait(() -> {
            lobbyController.sendPendingInput(Set.of());
            lobbyController.sendPendingInput(Set.of());
        });

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Move(local.x(), local.y(), local.direction()));
    }

    private void receive(ServerMsg... messages) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (ServerMsg message : messages) {
                lobbyController.handleServerMessage(message);
            }
        });
    }

    private static Image iconImage(JButton button) {
        return ((ImageIcon) button.getIcon()).getImage();
    }
}
