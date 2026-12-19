package networkgame.client.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.client.audio.RecordingAudio;
import networkgame.client.audio.SoundPlayer;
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
    @DisplayName("LOAD_GAME은 로딩 화면을 띄우고 튜토리얼이 끝날 때까지 완료를 보내지 않는다")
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
            assertThat(loading.tutorialGame).isEqualTo(MiniGameType.DODGE);
            assertThat(sent).isEmpty();
            assertThat(game.messages).isEmpty();
        });
    }

    @Test
    @DisplayName("튜토리얼 완료를 같은 회차에 한 번만 전송한다")
    void acknowledgesTutorialOnlyOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen loading = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            ScreenRouter router = createRouter(new TestScreen(), loading, TestScreen::new, sent::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.TRAIN));

            // when
            loading.finishTutorial.run();
            loading.finishTutorial.run();

            // then
            assertThat(sent).containsExactly(new ClientMsg.LoadComplete(1));
        });
    }

    @Test
    @DisplayName("취소한 튜토리얼의 완료 알림은 다음 회차에서 무시한다")
    void ignoresCompletionFromCancelledTutorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen loading = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            ScreenRouter router = createRouter(new TestScreen(), loading, TestScreen::new, sent::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            Runnable cancelledCompletion = loading.finishTutorial;
            router.routeServerMessage(new ServerMsg.LoadingCancelled(1));
            router.routeServerMessage(new ServerMsg.LoadGame(2, MiniGameType.TRAIN));

            // when
            cancelledCompletion.run();

            // then
            assertThat(sent).isEmpty();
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
            TestScreen lobby = new TestScreen();
            TestScreen loading = new TestScreen();
            TestScreen game = new TestScreen();
            ScreenRouter router = createRouter(lobby, loading, () -> game, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));

            // when
            router.updateFrame(Set.of(Direction.LEFT), List.of(Direction.UP, Direction.UP));
            router.sendPendingInput(Set.of(Direction.LEFT));

            // then
            assertThat(loading.pressed).isEmpty();
            assertThat(loading.presses).isEmpty();
            assertThat(loading.inputSends).isZero();
            assertThat(lobby.inputSends).isZero();
            assertThat(game.inputSends).isZero();
        });
    }

    @Test
    @DisplayName("START 뒤에는 준비한 경기 화면에 키 입력과 전송을 전달한다")
    void forwardsInputAfterStart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            TestScreen loading = new TestScreen();
            TestScreen game = new TestScreen();
            ScreenRouter router = createRouter(lobby, loading, () -> game, message -> {});
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            router.routeServerMessage(new ServerMsg.Start(List.of()));

            // when
            router.updateFrame(Set.of(Direction.RIGHT), List.of(Direction.UP, Direction.UP));
            router.sendPendingInput(Set.of(Direction.LEFT));

            // then
            assertThat(game.pressed).containsExactly(Direction.RIGHT);
            assertThat(game.presses).containsExactly(Direction.UP, Direction.UP);
            assertThat(game.sentDirections).containsExactly(Direction.LEFT);
            assertThat(game.inputSends).isEqualTo(1);
            assertThat(lobby.inputSends).isZero();
            assertThat(loading.inputSends).isZero();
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
            router.updateFrame(Set.of(Direction.UP), List.of(Direction.UP, Direction.UP));
            router.sendPendingInput(Set.of(Direction.LEFT));

            // then
            assertThat(router.currentScreen()).isSameAs(lobby);
            assertThat(lobby.pressed).containsExactly(Direction.UP);
            assertThat(lobby.presses).isEmpty();
            assertThat(lobby.inputSends).isEqualTo(1);
            assertThat(loading.deactivations).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("경기 화면 준비에 실패해도 현재 회차의 취소는 로비에 전달한다")
    void acceptsCancellationAfterFailedPreparation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            TestScreen lobby = new TestScreen();
            List<ClientMsg> sent = new ArrayList<>();
            ScreenRouter router = createRouter(
                    lobby,
                    new TestScreen(),
                    () -> {
                        throw new IllegalStateException("준비 실패");
                    },
                    sent::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            ServerMsg.LoadingCancelled cancelled = new ServerMsg.LoadingCancelled(1);

            // when
            router.routeServerMessage(new ServerMsg.Start(List.of()));
            router.routeServerMessage(cancelled);

            // then
            assertThat(router.currentScreen()).isSameAs(lobby);
            assertThat(lobby.messages).containsExactly(cancelled);
            assertThat(sent).isEmpty();
        });
    }

    @Test
    @DisplayName("취소한 회차의 퇴장 기록은 수신 순서대로 한 번만 로비에 전달한다")
    void deliversDeparturesInOrderOnlyForTheCancelledRound() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.startLoading();
            ServerMsg.Left firstDeparture = new ServerMsg.Left(3);
            ServerMsg.Left secondDeparture = new ServerMsg.Left(2);
            fixture.router.routeServerMessage(firstDeparture);
            fixture.router.routeServerMessage(secondDeparture);
            ServerMsg.LoadingCancelled firstCancellation = new ServerMsg.LoadingCancelled(1);
            ServerMsg.LoadingCancelled secondCancellation = new ServerMsg.LoadingCancelled(2);

            // when
            fixture.router.routeServerMessage(firstCancellation);
            fixture.router.routeServerMessage(firstCancellation);
            fixture.router.routeServerMessage(new ServerMsg.LoadGame(2, MiniGameType.TRAIN));
            fixture.router.routeServerMessage(firstCancellation);
            fixture.router.routeServerMessage(secondCancellation);

            // then
            assertThat(fixture.lobby.messages)
                    .containsExactly(firstDeparture, secondDeparture, firstCancellation, secondCancellation);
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
            TestScreen loading = new TestScreen();
            ScreenRouter router = createRouter(
                    new TestScreen(),
                    loading,
                    () -> {
                        if (++creations[0] > 1) throw new IllegalStateException("준비 실패");
                        return game;
                    },
                    sent::add);
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
            loading.finishTutorial.run();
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
            EnumMap<MiniGameType, Supplier<ScreenController>> noGameScreens = new EnumMap<>(MiniGameType.class);

            // when
            Throwable failure = catchThrowable(() -> new ScreenRouter(
                    new TestScreen(),
                    TestScreen::new,
                    noGameScreens,
                    message -> {},
                    result -> new TestScreen(),
                    new RecordingAudio().player()));

            // then
            assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DODGE");
        });
    }

    @Test
    @DisplayName("등록하지 않은 로딩 화면은 라우터 구성 시 거부한다")
    void rejectsUnregisteredLoadingScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // when
            Throwable failure = catchThrowable(() -> new ScreenRouter(
                    new TestScreen(),
                    null,
                    gameScreens(TestScreen::new),
                    message -> {},
                    result -> new TestScreen(),
                    new RecordingAudio().player()));

            // then
            assertThat(failure).isInstanceOf(NullPointerException.class).hasMessageContaining("로딩 화면");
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
    @DisplayName("로비에서는 순위 메시지로 화면을 전환하지 않는다")
    void ignoresResultInLobby() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();

            // when
            fixture.router.routeServerMessage(fixture.result);

            // then
            assertThat(fixture.shown).isEmpty();
            assertThat(fixture.router.currentScreen()).isSameAs(fixture.lobby);
        });
    }

    @Test
    @DisplayName("로딩 중에는 순위 메시지로 화면을 전환하지 않는다")
    void ignoresResultDuringLoading() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.startLoading();

            // when
            fixture.router.routeServerMessage(fixture.result);

            // then
            assertThat(fixture.shown).isEmpty();
            assertThat(fixture.router.currentScreen()).isSameAs(fixture.loading);
        });
    }

    @Test
    @DisplayName("같은 결과를 반복 수신해도 화면을 한 번만 전환한다")
    void showsResultOnlyOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.startGame();

            // when
            fixture.router.routeServerMessage(fixture.result);
            fixture.router.routeServerMessage(fixture.result);

            // then
            assertThat(fixture.shown).containsExactly(fixture.result);
            assertThat(fixture.router.currentScreen()).isSameAs(fixture.resultScreen);
            assertThat(fixture.game.deactivations).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("결과 화면에서 이동 입력을 전송하지 않는다")
    void stopsMovementInputOnResultScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.showResult();

            // when
            fixture.router.sendPendingInput(Set.of(Direction.RIGHT));

            // then
            assertThat(fixture.resultScreen.inputSends).isZero();
        });
    }

    @Test
    @DisplayName("결과 뒤 다음 경기의 로딩 화면으로 전환한다")
    void loadsNextGameFromResultScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.showResult();

            // when
            fixture.router.routeServerMessage(new ServerMsg.LoadGame(2, MiniGameType.TRAIN));

            // then
            assertThat(fixture.router.currentScreen()).isSameAs(fixture.loading);
            assertThat(fixture.resultScreen.deactivations).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("결과 뒤 같은 다음 경기 로딩 요청에 한 번만 응답한다")
    void acknowledgesNextGameLoadingOnlyOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.showResult();
            fixture.sent.clear();
            ServerMsg.LoadGame next = new ServerMsg.LoadGame(2, MiniGameType.TRAIN);

            // when
            fixture.router.routeServerMessage(next);
            fixture.router.routeServerMessage(next);
            fixture.loading.finishTutorial.run();

            // then
            assertThat(fixture.sent).containsExactly(new ClientMsg.LoadComplete(next.loadingId()));
        });
    }

    @Test
    @DisplayName("결과 뒤 로비로 돌아오면 기존 로비에 복귀 메시지를 한 번만 전달한다")
    void restoresLobbyFromServerRosterAfterResult() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.showResult();
            ServerMsg.LobbyReturned returned = new ServerMsg.LobbyReturned(List.of());

            // when
            fixture.router.routeServerMessage(returned);
            fixture.router.routeServerMessage(returned);

            // then
            assertThat(fixture.router.currentScreen()).isSameAs(fixture.lobby);
            assertThat(fixture.lobby.messages).containsExactly(returned);
        });
    }

    @Test
    @DisplayName("입장 승인, 경기 시작, 결과와 로비 복귀에 맞춰 한 곡씩 재생한다")
    void changesTracksOnlyOnAcceptedTransitions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();

            // when
            fixture.router.routeServerMessage(new ServerMsg.Welcome(7, List.of()));
            fixture.startGame();
            fixture.router.routeServerMessage(new ServerMsg.Start(List.of()));
            fixture.router.routeServerMessage(fixture.result);
            fixture.router.routeServerMessage(new ServerMsg.LobbyReturned(List.of()));

            // then
            assertThat(fixture.audio.events())
                    .containsExactly(
                            "rewind BLUE_HOUR_BAKERY",
                            "loop BLUE_HOUR_BAKERY",
                            "stop BLUE_HOUR_BAKERY",
                            "rewind ALLEY_CAT_SHUFFLE",
                            "loop ALLEY_CAT_SHUFFLE",
                            "play START",
                            "stop ALLEY_CAT_SHUFFLE",
                            "stop START",
                            "play VICTORY",
                            "stop VICTORY",
                            "rewind BLUE_HOUR_BAKERY",
                            "loop BLUE_HOUR_BAKERY");
        });
    }

    @Test
    @DisplayName("준비하던 경기를 취소하면 경기 음악 없이 로비 곡으로 돌아온다")
    void restoresLobbyMusicOnlyForCurrentCancellation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.startLoading();

            // when
            fixture.router.routeServerMessage(new ServerMsg.LoadingCancelled(2));
            fixture.router.routeServerMessage(new ServerMsg.LoadingCancelled(1));
            fixture.router.routeServerMessage(new ServerMsg.Start(List.of()));

            // then
            assertThat(fixture.audio.events()).containsExactly("rewind BLUE_HOUR_BAKERY", "loop BLUE_HOUR_BAKERY");
        });
    }

    @Test
    @DisplayName("음소거 중 열차 경기를 시작하면 해제할 때 열차 곡만 재생한다")
    void unmutesOnlyTheCurrentGameTrack() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.audio.player().toggleMute();
            fixture.router.routeServerMessage(new ServerMsg.Welcome(7, List.of()));

            // when
            fixture.router.routeServerMessage(new ServerMsg.LoadGame(2, MiniGameType.TRAIN));
            fixture.router.routeServerMessage(new ServerMsg.Start(List.of()));
            fixture.audio.player().toggleMute();

            // then
            assertThat(fixture.audio.events())
                    .containsExactly(
                            "rewind BLUE_HOUR_BAKERY", "stop BLUE_HOUR_BAKERY", "rewind DINING_CAR", "loop DINING_CAR");
        });
    }

    @Test
    @DisplayName("공동 1등인 내 결과가 다시 와도 승리음은 한 번만 울린다")
    void playsVictoryOnceForSharedFirstPlace() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.router.routeServerMessage(new ServerMsg.Welcome(7, List.of()));
            fixture.startGame();
            var result = new ServerMsg.GameResult(
                    MiniGameType.DODGE, List.of(new GameStanding(12, "모카", 1, 1), new GameStanding(7, "구름", 0, 1)));

            // when
            fixture.router.routeServerMessage(result);
            fixture.router.routeServerMessage(result);

            // then
            assertThat(fixture.audio.events())
                    .filteredOn(event -> event.startsWith("play "))
                    .containsExactly("play START", "play VICTORY");
        });
    }

    @Test
    @DisplayName("다른 참가자만 1등이면 승리음이 나지 않는다")
    void skipsVictoryForOtherPlayers() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.router.routeServerMessage(new ServerMsg.Welcome(12, List.of()));
            fixture.startGame();

            // when
            fixture.router.routeServerMessage(new ServerMsg.GameResult(
                    MiniGameType.DODGE, List.of(new GameStanding(7, "구름", 0, 1), new GameStanding(12, "모카", 1, 2))));

            // then
            assertThat(fixture.audio.events()).doesNotContain("play VICTORY");
        });
    }

    @Test
    @DisplayName("돌진 결과에서는 탈락음만 유지하고 로비로 돌아가면 탈락음도 멈춘다")
    void keepsOnlyEliminationSoundUntilLobby() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            ResultFixture fixture = new ResultFixture();
            fixture.router.routeServerMessage(new ServerMsg.Welcome(12, List.of()));
            fixture.startGame();
            var audio = fixture.audio.player();
            audio.play(SoundPlayer.Effect.CHARGE);
            audio.play(SoundPlayer.Effect.OUT);

            // when
            fixture.router.routeServerMessage(new ServerMsg.GameResult(
                    MiniGameType.DODGE, List.of(new GameStanding(7, "구름", 0, 1), new GameStanding(12, "모카", 1, 2))));
            var atResult = fixture.audio.events();
            fixture.router.routeServerMessage(new ServerMsg.LobbyReturned(List.of()));

            // then
            assertThat(atResult)
                    .contains("stop CHARGE", "stop ALLEY_CAT_SHUFFLE")
                    .doesNotContain("stop OUT");
            assertThat(fixture.audio.events()).containsSubsequence("stop OUT", "loop BLUE_HOUR_BAKERY");
        });
    }

    private static final class ResultFixture {
        private final TestScreen lobby = new TestScreen();
        private final TestScreen loading = new TestScreen();
        private final TestScreen game = new TestScreen();
        private final TestScreen resultScreen = new TestScreen();
        private final List<ServerMsg.GameResult> shown = new ArrayList<>();
        private final List<ClientMsg> sent = new ArrayList<>();
        private final ServerMsg.GameResult result =
                new ServerMsg.GameResult(MiniGameType.DODGE, List.of(new GameStanding(7, "구름", 0, 1)));
        private final RecordingAudio audio = new RecordingAudio();
        private final ScreenRouter router = new ScreenRouter(
                lobby,
                () -> loading,
                gameScreens(() -> game),
                sent::add,
                result -> {
                    shown.add(result);
                    return resultScreen;
                },
                audio.player());

        private void startLoading() {
            router.routeServerMessage(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
        }

        private void startGame() {
            startLoading();
            router.routeServerMessage(new ServerMsg.Start(List.of()));
        }

        private void showResult() {
            startGame();
            router.routeServerMessage(result);
        }
    }

    private static ScreenRouter createRouter(
            ScreenController lobby,
            LoadingScreen loading,
            Supplier<ScreenController> gameFactory,
            Consumer<ClientMsg> send) {
        return new ScreenRouter(
                lobby,
                () -> loading,
                gameScreens(gameFactory),
                send,
                result -> new TestScreen(),
                new RecordingAudio().player());
    }

    private static EnumMap<MiniGameType, Supplier<ScreenController>> gameScreens(
            Supplier<ScreenController> dodgeFactory) {
        EnumMap<MiniGameType, Supplier<ScreenController>> factories = new EnumMap<>(MiniGameType.class);
        factories.put(MiniGameType.DODGE, dodgeFactory);
        factories.put(MiniGameType.TRAIN, TestScreen::new);
        return factories;
    }

    private static final class TestScreen implements LoadingScreen {
        private final JPanel view = new JPanel();
        private final List<ServerMsg> messages = new ArrayList<>();
        private Set<Direction> pressed = Set.of();
        private List<Direction> presses = List.of();
        private Set<Direction> sentDirections;
        private int inputSends;
        private int deactivations;
        private MiniGameType tutorialGame;
        private Runnable finishTutorial;

        @Override
        public void showTutorialWhenLoaded(MiniGameType gameType, Runnable onFinished) {
            tutorialGame = gameType;
            finishTutorial = onFinished;
        }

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
        public void onKeyPresses(List<Direction> presses) {
            this.presses = presses;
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
