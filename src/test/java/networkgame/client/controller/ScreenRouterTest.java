package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScreenRouterTest {
    @Test
    @DisplayName("LOAD_GAME은 이전 화면을 비활성화하고 새 경기 화면을 창에 띄운다")
    void preparesAndShowsGameScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen game = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            TestWindow window = new TestWindow();
            ScreenRouter router = new ScreenRouter(lobby, () -> game, sent::add, window);

            // when
            router.routeServerMessage(new ServerMsg.LoadGame(1));

            // then
            assertThat(window.shown).containsExactly(game);
            assertThat(router.currentScreen()).isSameAs(game);
            assertThat(lobby.deactivations).isEqualTo(1);
            assertThat(sent).containsExactly(new ClientMsg.LoadComplete(1));
        });
    }

    @Test
    @DisplayName("LOADING에서는 키 입력을 비우고 입력 메시지를 보내지 않는다")
    void blocksInputWhileLoading() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen game = new TestScreen();
            ScreenRouter router = new ScreenRouter(new TestScreen(), () -> game, message -> {}, new TestWindow());
            router.routeServerMessage(new ServerMsg.LoadGame(1));

            // when
            router.updateFrame(Set.of(Direction.LEFT));
            router.sendPendingInput();

            // then
            assertThat(game.pressed).isEmpty();
            assertThat(game.inputSends).isZero();
        });
    }

    @Test
    @DisplayName("START 뒤에는 준비한 경기 화면에 키 입력과 전송을 전달한다")
    void forwardsInputAfterStart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen game = new TestScreen();
            ScreenRouter router = new ScreenRouter(new TestScreen(), () -> game, message -> {}, new TestWindow());
            router.routeServerMessage(new ServerMsg.LoadGame(1));
            router.routeServerMessage(new ServerMsg.Start(List.of()));

            // when
            router.updateFrame(Set.of(Direction.RIGHT));
            router.sendPendingInput();

            // then
            assertThat(game.pressed).containsExactly(Direction.RIGHT);
            assertThat(game.inputSends).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("로딩 취소 뒤에는 로비로 돌아가 입력 전송을 재개한다")
    void resumesLobbyInputAfterCancellation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen game = new TestScreen();
            ScreenRouter router = new ScreenRouter(lobby, () -> game, message -> {}, new TestWindow());
            router.routeServerMessage(new ServerMsg.LoadGame(1));
            router.routeServerMessage(new ServerMsg.LoadingCancelled(1));

            // when
            router.updateFrame(Set.of(Direction.UP));
            router.sendPendingInput();

            // then
            assertThat(router.currentScreen()).isSameAs(lobby);
            assertThat(lobby.pressed).containsExactly(Direction.UP);
            assertThat(lobby.inputSends).isEqualTo(1);
            assertThat(game.deactivations).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("새 로딩 준비 실패 뒤 START가 와도 이전 경기 화면을 시작하지 않는다")
    void ignoresStartAfterFailedReplacement() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen game = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            int[] creations = {0};
            ScreenRouter router = new ScreenRouter(
                    new TestScreen(),
                    () -> {
                        if (++creations[0] > 1) throw new IllegalStateException("준비 실패");
                        return game;
                    },
                    sent::add,
                    new TestWindow());
            router.routeServerMessage(new ServerMsg.LoadGame(1));
            router.routeServerMessage(new ServerMsg.LoadGame(2));

            // when
            router.routeServerMessage(new ServerMsg.Start(List.of()));

            // then
            assertThat(game.messages).isEmpty();
            assertThat(sent).containsExactly(new ClientMsg.LoadComplete(1));
        });
    }

    private static final class TestWindow implements ScreenWindow {
        private final List<ScreenController> shown = new ArrayList<>();

        @Override
        public void open(ScreenController firstScreen, Runnable onClosed) {
            shown.add(firstScreen);
        }

        @Override
        public void showScreen(ScreenController screen) {
            shown.add(screen);
        }

        @Override
        public void updateTitle(String title) {}

        @Override
        public Set<Direction> pressedKeys() {
            return Set.of();
        }

        @Override
        public boolean isClosing() {
            return false;
        }

        @Override
        public void closeOnReject(RejectReason reason) {}

        @Override
        public void closeOnConnectionLost() {}
    }

    private static final class TestScreen implements ScreenController {
        private final JPanel view = new JPanel();
        private final List<ServerMsg> messages = new ArrayList<>();
        private Set<Direction> pressed = Set.of();
        private int inputSends;
        private int deactivations;

        @Override
        public JComponent view() {
            return view;
        }

        @Override
        public String windowTitle() {
            return "테스트";
        }

        @Override
        public void handle(ServerMsg serverMsg) {
            messages.add(serverMsg);
        }

        @Override
        public void updateFrame(Set<Direction> pressed) {
            this.pressed = Set.copyOf(pressed);
        }

        @Override
        public void sendPendingInput() {
            inputSends++;
        }

        @Override
        public void deactivate() {
            deactivations++;
        }
    }
}
