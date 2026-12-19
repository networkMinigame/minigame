package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.EnumMap;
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
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScreenRouterTest {
    @Test
    @DisplayName("START 이후 강아지 상태를 현재 경기 화면에 전달한다")
    void forwardsDogWaveToCurrentGameScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen game = new TestScreen();
            ScreenRouter router = createRouter(new TestScreen(), new TestScreen(), () -> game, message -> {});
            ServerMsg.DogWaveState wave = new ServerMsg.DogWaveState(List.of());
            ServerMsg.Start start = new ServerMsg.Start(List.of());
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(start);

            // when
            router.routeServerMessage(wave);

            // then
            assertThat(game.messages).containsExactly(start, wave);
        });
    }

    @Test
    @DisplayName("LOAD_GAME은 로딩 화면을 띄우고 경기 화면을 준비한 뒤 LOAD_COMPLETE를 보낸다")
    void showsLoadingScreenAndPreparesGame() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen loading = new TestScreen();
            TestScreen game = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            List<ScreenController> shown = new ArrayList<>();
            ScreenRouter router = createRouter(lobby, loading, () -> game, sent::add);
            router.setScreenChangeListener(shown::add);

            // when
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));

            // then
            assertThat(shown).containsExactly(loading);
            assertThat(router.currentScreen()).isSameAs(loading);
            assertThat(lobby.deactivations).isEqualTo(1);
            assertThat(sent).containsExactly(new ClientMsg.LoadComplete(1));
            assertThat(game.messages).isEmpty();
        });
    }

    @Test
    @DisplayName("START는 준비한 경기 화면에 전달한 뒤 로딩 화면과 교체한다")
    void showsGameScreenOnStart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen loading = new TestScreen();
            TestScreen game = new TestScreen();
            List<ScreenController> shown = new ArrayList<>();
            ScreenRouter router = createRouter(new TestScreen(), loading, () -> game, message -> {});
            router.setScreenChangeListener(shown::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            ServerMsg.Start start = new ServerMsg.Start(List.of());

            // when
            router.routeServerMessage(start);

            // then
            assertThat(shown).containsExactly(loading, game);
            assertThat(router.currentScreen()).isSameAs(game);
            assertThat(game.messages).containsExactly(start);
            assertThat(loading.deactivations).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("LOADING에서는 키 입력을 비우고 입력 메시지를 보내지 않는다")
    void blocksInputWhileLoading() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen loading = new TestScreen();
            ScreenRouter router = createRouter(new TestScreen(), loading, TestScreen::new, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));

            // when
            router.updateFrame(Set.of(Direction.LEFT));
            router.sendPendingInput(Set.of(Direction.LEFT));

            // then
            assertThat(loading.pressed).isEmpty();
            assertThat(loading.inputSends).isZero();
        });
    }

    @Test
    @DisplayName("START 뒤에는 준비한 경기 화면에 키 입력과 전송을 전달한다")
    void forwardsInputAfterStart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen game = new TestScreen();
            ScreenRouter router = createRouter(new TestScreen(), new TestScreen(), () -> game, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.Start(List.of()));

            // when
            router.updateFrame(Set.of(Direction.RIGHT));
            router.sendPendingInput(Set.of(Direction.LEFT));

            // then
            assertThat(game.pressed).containsExactly(Direction.RIGHT);
            assertThat(game.sentDirections).containsExactly(Direction.LEFT);
            assertThat(game.inputSends).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("로딩 취소 뒤에는 로비로 돌아가 입력 전송을 재개한다")
    void resumesLobbyInputAfterCancellation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen loading = new TestScreen();
            ScreenRouter router = createRouter(lobby, loading, TestScreen::new, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.LoadingCancelled(1));

            // when
            router.updateFrame(Set.of(Direction.UP));
            router.sendPendingInput(Set.of(Direction.LEFT));

            // then
            assertThat(router.currentScreen()).isSameAs(lobby);
            assertThat(lobby.pressed).containsExactly(Direction.UP);
            assertThat(lobby.inputSends).isEqualTo(1);
            assertThat(loading.deactivations).isEqualTo(1);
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
                    new TestScreen(),
                    () -> {
                        if (++creations[0] > 1) throw new IllegalStateException("준비 실패");
                        return game;
                    },
                    sent::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.LoadGame(2, MiniGameType.DODGE));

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
            Map<ScreenType, Supplier<ScreenController>> factories =
                    Map.of(ScreenType.LOBBY, TestScreen::new, ScreenType.LOADING, TestScreen::new);
            EnumMap<MiniGameType, Supplier<ScreenController>> noGameScreens = new EnumMap<>(MiniGameType.class);

            // when / then
            assertThatThrownBy(
                            () -> new ScreenRouter(factories, noGameScreens, message -> {}, result -> new TestScreen()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("DODGE");
        });
    }

    @Test
    @DisplayName("등록하지 않은 로딩 화면은 라우터 구성 시 거부한다")
    void rejectsUnregisteredLoadingScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            Map<ScreenType, Supplier<ScreenController>> factories = Map.of(ScreenType.LOBBY, TestScreen::new);

            // when / then
            assertThatThrownBy(() -> new ScreenRouter(
                            factories, gameScreens(TestScreen::new), message -> {}, result -> new TestScreen()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("LOADING");
        });
    }

    @Test
    @DisplayName("로딩 취소 뒤 다시 준비하면 등록된 함수로 새 경기 화면을 만든다")
    void createsFreshGameScreenForNewLoading() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<TestScreen> games = new ArrayList<>();
            Supplier<ScreenController> gameFactory = () -> {
                TestScreen game = new TestScreen();
                games.add(game);
                return game;
            };
            ScreenRouter router = createRouter(new TestScreen(), new TestScreen(), gameFactory, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.LoadingCancelled(1));

            // when
            router.routeServerMessage(new ServerMsg.LoadGame(2, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.Start(List.of()));

            // then
            assertThat(games).hasSize(2);
            assertThat(router.currentScreen()).isSameAs(games.get(1));
        });
    }

    @Test
    @DisplayName("START 이후 경기 이동 메시지를 현재 경기 화면에 전달한다")
    void forwardsMovementToCurrentGameScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen game = new TestScreen();
            ScreenRouter router = createRouter(new TestScreen(), new TestScreen(), () -> game, message -> {});
            ServerMsg.GameMoveState movement = new ServerMsg.GameMoveState(List.of());
            ServerMsg.Start start = new ServerMsg.Start(List.of());
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(start);

            // when
            router.routeServerMessage(movement);

            // then
            assertThat(game.messages).containsExactly(start, movement);
        });
    }

    @Test
    @DisplayName("현재 경기의 결과만 한 번 표시하고 이동 입력 전송을 중단한다")
    void showsCurrentResultOnceAndStopsMovementInput() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen loading = new TestScreen();
            TestScreen game = new TestScreen();
            TestScreen resultScreen = new TestScreen();
            List<ServerMsg.GameResult> shown = new ArrayList<>();
            ScreenRouter router = new ScreenRouter(
                    Map.of(ScreenType.LOBBY, () -> lobby, ScreenType.LOADING, () -> loading),
                    gameScreens(() -> game),
                    message -> {},
                    result -> {
                        shown.add(result);
                        return resultScreen;
                    });
            ServerMsg.GameResult result =
                    new ServerMsg.GameResult(MiniGameType.DODGE, List.of(new GameStanding(7, "구름", 0, 1)));
            router.routeServerMessage(result);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(result);
            router.routeServerMessage(new ServerMsg.Start(List.of()));
            router.routeServerMessage(new ServerMsg.GameResult(MiniGameType.TRAIN, List.of()));

            // when
            router.routeServerMessage(result);
            router.routeServerMessage(result);
            router.sendPendingInput(Set.of(Direction.RIGHT));

            // then
            assertThat(shown).containsExactly(result);
            assertThat(router.currentScreen()).isSameAs(resultScreen);
            assertThat(game.deactivations).isEqualTo(1);
            assertThat(resultScreen.inputSends).isZero();
        });
    }

    @Test
    @DisplayName("결과 표시 후 서버가 다음 경기를 요청하면 로딩 화면으로 전환한다")
    void loadsNextGameFromResultScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen loading = new TestScreen();
            TestScreen resultScreen = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            ScreenRouter router = new ScreenRouter(
                    Map.of(ScreenType.LOBBY, TestScreen::new, ScreenType.LOADING, () -> loading),
                    gameScreens(TestScreen::new),
                    sent::add,
                    result -> resultScreen);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.Start(List.of()));
            router.routeServerMessage(new ServerMsg.GameResult(MiniGameType.DODGE, List.of()));
            sent.clear();

            // when
            ServerMsg.LoadGame next = new ServerMsg.LoadGame(2, MiniGameType.TRAIN);
            router.routeServerMessage(next);
            router.routeServerMessage(next);

            // then
            assertThat(router.currentScreen()).isSameAs(loading);
            assertThat(resultScreen.deactivations).isEqualTo(1);
            assertThat(sent).containsExactly(new ClientMsg.LoadComplete(2));
        });
    }

    @Test
    @DisplayName("결과 뒤 로비 복귀 메시지를 받으면 기존 로비에 서버 명단을 한 번만 전달한다")
    void restoresLobbyFromServerRosterAfterResult() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            ScreenRouter router = createRouter(lobby, new TestScreen(), TestScreen::new, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.Start(List.of()));
            router.routeServerMessage(new ServerMsg.GameResult(MiniGameType.DODGE, List.of()));
            ServerMsg.LobbyReturned returned = new ServerMsg.LobbyReturned(List.of());

            // when
            router.routeServerMessage(returned);
            router.routeServerMessage(returned);

            // then
            assertThat(router.currentScreen()).isSameAs(lobby);
            assertThat(lobby.messages).containsExactly(returned);
        });
    }

    private static ScreenRouter createRouter(
            ScreenController lobby,
            ScreenController loading,
            Supplier<ScreenController> gameFactory,
            Consumer<ClientMsg> send) {
        return new ScreenRouter(
                Map.of(ScreenType.LOBBY, () -> lobby, ScreenType.LOADING, () -> loading),
                gameScreens(gameFactory),
                send,
                result -> new TestScreen());
    }

    private static EnumMap<MiniGameType, Supplier<ScreenController>> gameScreens(
            Supplier<ScreenController> dodgeFactory) {
        EnumMap<MiniGameType, Supplier<ScreenController>> factories = new EnumMap<>(MiniGameType.class);
        factories.put(MiniGameType.DODGE, dodgeFactory);
        factories.put(MiniGameType.TRAIN, TestScreen::new);
        return factories;
    }

    private static final class TestScreen implements ScreenController {
        private final JPanel view = new JPanel();
        private final List<ServerMsg> messages = new ArrayList<>();
        private Set<Direction> pressed = Set.of();
        private Set<Direction> sentDirections;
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
        public void sendPendingInput(Set<Direction> pressed) {
            sentDirections = Set.copyOf(pressed);
            inputSends++;
        }

        @Override
        public void deactivate() {
            deactivations++;
        }
    }
}
