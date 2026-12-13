package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScreenRouterTest {
    @Test
    @DisplayName("LOAD_GAME은 이전 화면을 비활성화하고 새 경기 화면을 리스너에 알린다")
    void preparesAndNotifiesGameScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen game = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            List<ScreenController> shown = new ArrayList<>();
            ScreenRouter router = createRouter(lobby, () -> game, sent::add);
            router.setScreenChangeListener(shown::add);

            // when
            router.routeServerMessage(new ServerMsg.LoadGame(1));

            // then
            assertThat(shown).containsExactly(game);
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
            ScreenRouter router = createRouter(new TestScreen(), () -> game, message -> {});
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
            ScreenRouter router = createRouter(new TestScreen(), () -> game, message -> {});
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
            ScreenRouter router = createRouter(lobby, () -> game, message -> {});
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
            ScreenRouter router = createRouter(
                    new TestScreen(),
                    () -> {
                        if (++creations[0] > 1) throw new IllegalStateException("준비 실패");
                        return game;
                    },
                    sent::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1));
            router.routeServerMessage(new ServerMsg.LoadGame(2));

            // when
            router.routeServerMessage(new ServerMsg.Start(List.of()));

            // then
            assertThat(game.messages).isEmpty();
            assertThat(sent).containsExactly(new ClientMsg.LoadComplete(1));
        });
    }

    @Test
    @DisplayName("등록하지 않은 경기 화면은 라우터 구성 시 거부한다")
    void rejectsUnregisteredGameScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            Map<ScreenType, Supplier<ScreenController>> factories = Map.of(ScreenType.LOBBY, TestScreen::new);

            // when / then
            assertThatThrownBy(() -> new ScreenRouter(factories, ScreenType.DODGE, message -> {}))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("DODGE");
        });
    }

    @Test
    @DisplayName("로딩 취소 뒤 다시 준비하면 등록된 함수로 새 경기 화면을 만든다")
    void createsFreshGameScreenForNewLoading() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            ScreenRouter router = createRouter(lobby, TestScreen::new, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1));
            ScreenController firstGame = router.currentScreen();
            router.routeServerMessage(new ServerMsg.LoadingCancelled(1));

            // when
            router.routeServerMessage(new ServerMsg.LoadGame(2));

            // then
            assertThat(router.currentScreen()).isNotSameAs(firstGame).isNotSameAs(lobby);
        });
    }

    private static ScreenRouter createRouter(
            ScreenController lobby, Supplier<ScreenController> gameFactory, Consumer<ClientMsg> send) {
        return new ScreenRouter(
                Map.of(ScreenType.LOBBY, () -> lobby, ScreenType.DODGE, gameFactory), ScreenType.DODGE, send);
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
        public void handleServerMessage(ServerMsg serverMsg) {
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
