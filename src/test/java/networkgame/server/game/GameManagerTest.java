package networkgame.server.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Optional;
import networkgame.game.MiniGame;
import networkgame.game.dodge.DodgeMatch;
import networkgame.game.train.TrainMatch;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GameManagerTest {
    private final GameManager gameManager = new GameManager(FixedIndexRandom.pickingDodge());
    private final List<PlayerInfo> players = List.of(
            new PlayerInfo(3, "Dong9", 2, 836, 470, Direction.DOWN),
            new PlayerInfo(1, "박지호", 0, 956, 470, Direction.LEFT));
    private final List<Long> sessionIds = List.of(100L, 200L);

    @Test
    @DisplayName("로비에서는 진행 중인 경기를 반환하지 않는다")
    void hasNoPlayingGameInLobby() {
        // given
        GameManager gameManager = new GameManager();

        // when
        MiniGame playingGame = gameManager.playingGame();

        // then
        assertThat(playingGame).isNull();
    }

    @Test
    @DisplayName("경기 객체가 생성되어 있어도 로딩 중에는 진행 중인 경기를 반환하지 않는다")
    void hidesGameWhileLoading() {
        // given
        gameManager.tryStartGame(100, players, sessionIds, 0);
        MiniGame preparedGame = gameManager.currentGame();

        // when
        MiniGame playingGame = gameManager.playingGame();

        // then
        assertThat(preparedGame).isNotNull();
        assertThat(playingGame).isNull();
    }

    @Test
    @DisplayName("경기 시작 후에는 생성한 경기를 진행 중인 경기로 반환한다")
    void returnsStartedGame() {
        // given
        long loadingId = gameManager
                .tryStartGame(100, players, sessionIds, 0)
                .orElseThrow()
                .loadingId();
        gameManager.completeLoading(100, loadingId);
        gameManager.completeLoading(200, loadingId);
        gameManager.startLoadedGame(2_000);
        MiniGame preparedGame = gameManager.currentGame();

        // when
        MiniGame playingGame = gameManager.playingGame();

        // then
        assertThat(playingGame).isSameAs(preparedGame);
    }

    @Test
    @DisplayName("시작 요청을 승인하면 로딩 회차를 만들고 LOAD_GAME을 반환한다")
    void startsLoadingBeforePlaying() {
        // given
        long nowMillis = 0;

        // when
        Optional<ServerMsg.LoadGame> result = gameManager.tryStartGame(100, players, sessionIds, nowMillis);

        // then
        assertThat(result).contains(new ServerMsg.LoadGame(1, MiniGameType.DODGE));
        assertThat(gameManager.phase()).isEqualTo(GamePhase.LOADING);
    }

    @Test
    @DisplayName("시작 가능한 종류 수 안에서 주입한 무작위 값으로 고른 종류의 경기를 보관한다")
    void picksGameTypeWithInjectedRandom() {
        // given
        FixedIndexRandom random = new FixedIndexRandom(0);
        GameManager fixedManager = new GameManager(random);

        // when
        Optional<ServerMsg.LoadGame> result = fixedManager.tryStartGame(100, players, sessionIds, 0);

        // then
        assertThat(random.requestedBounds).containsExactly(2);
        assertThat(result).map(ServerMsg.LoadGame::gameType).contains(MiniGameType.DODGE);
        assertThat(fixedManager.currentGame()).isInstanceOf(DodgeMatch.class);
    }

    @ParameterizedTest(name = "{0}명")
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("돌진 피하기와 열차 승객 세기는 2~4명일 때 후보가 된다")
    void includesDodgeAndTrainForSupportedPlayerCount(int playerCount) {
        // when
        List<MiniGameType> candidates = GameManager.startableTypes(playerCount);

        // then
        assertThat(candidates).containsExactly(MiniGameType.DODGE, MiniGameType.TRAIN);
    }

    @Test
    @DisplayName("두 번째 후보를 뽑으면 열차 승객 세기 경기를 보관한다")
    void createsTrainMatchWhenTrainIsPicked() {
        // given
        GameManager trainManager = new GameManager(new FixedIndexRandom(1));

        // when
        Optional<ServerMsg.LoadGame> result = trainManager.tryStartGame(100, players, sessionIds, 0);

        // then
        assertThat(result).map(ServerMsg.LoadGame::gameType).contains(MiniGameType.TRAIN);
        assertThat(trainManager.currentGame()).isInstanceOf(TrainMatch.class);
    }

    @ParameterizedTest(name = "{0}명")
    @ValueSource(ints = {0, 1, 5})
    @DisplayName("시작할 수 있는 종류가 없는 인원이면 후보가 비어 있다")
    void excludesAllTypesForUnsupportedPlayerCount(int playerCount) {
        // when
        List<MiniGameType> candidates = GameManager.startableTypes(playerCount);

        // then
        assertThat(candidates).isEmpty();
    }

    @Test
    @DisplayName("후보가 없으면 무작위 값을 뽑지 않고 시작을 거절한다")
    void doesNotDrawRandomWithoutCandidates() {
        // given
        FixedIndexRandom random = new FixedIndexRandom(0);
        GameManager fixedManager = new GameManager(random);

        // when
        Optional<ServerMsg.LoadGame> result =
                fixedManager.tryStartGame(100, List.of(players.getFirst()), List.of(100L), 0);

        // then
        assertThat(result).isEmpty();
        assertThat(random.requestedBounds).isEmpty();
    }

    @Test
    @DisplayName("전원 로딩 완료 후 실제 참가자 정보와 경기 시작 좌표를 반환한다")
    void createsStartingMessageAfterLoading() {
        // given
        long loadingId = gameManager
                .tryStartGame(100, players, sessionIds, 0)
                .orElseThrow()
                .loadingId();
        gameManager.completeLoading(100, loadingId);
        gameManager.completeLoading(200, loadingId);

        // when
        Optional<ServerMsg.Start> result = gameManager.startLoadedGame(2_000);

        // then
        assertThat(result)
                .contains(new ServerMsg.Start(List.of(
                        new GamePlayerInfo(3, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5))));
        assertThat(gameManager.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("중복 시작은 새 로딩 메시지를 만들지 않고 기존 경기를 유지한다")
    void preservesCreatedMatch() {
        // given
        gameManager.tryStartGame(100, players, sessionIds, 0);
        MiniGame original = gameManager.currentGame();

        // when
        Optional<ServerMsg.LoadGame> result = gameManager.tryStartGame(200, players, sessionIds, 1);

        // then
        assertThat(result).isEmpty();
        assertThat(gameManager.currentGame()).isSameAs(original);
    }

    @Test
    @DisplayName("인원이 부족하면 경기와 로딩 메시지 없이 로비를 유지한다")
    void rejectsInsufficientPlayers() {
        // given
        List<PlayerInfo> onePlayer = List.of(players.getFirst());

        // when
        Optional<ServerMsg.LoadGame> result = gameManager.tryStartGame(100, onePlayer, List.of(100L), 0);

        // then
        assertThat(result).isEmpty();
        assertThat(gameManager.currentGame()).isNull();
        assertThat(gameManager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기 생성에 실패하면 진행 단계만 LOADING으로 바뀌지 않는다")
    void preservesLobbyWhenMatchCreationFails() {
        // given
        List<PlayerInfo> duplicates = List.of(players.getFirst(), players.getFirst());

        // when
        Throwable thrown = catchThrowable(() -> gameManager.tryStartGame(100, duplicates, sessionIds, 0));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(gameManager.currentGame()).isNull();
        assertThat(gameManager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로딩 시간 초과 취소 시 경기 모델을 제거한다")
    void clearsMatchWhenLoadingTimesOut() {
        // given
        long loadingId = gameManager
                .tryStartGame(100, players, sessionIds, 0)
                .orElseThrow()
                .loadingId();

        // when
        Optional<ServerMsg.LoadingCancelled> result =
                gameManager.cancelLoadingIfTimedOut(LoadingTiming.LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(result).contains(new ServerMsg.LoadingCancelled(loadingId));
        assertThat(gameManager.currentGame()).isNull();
        assertThat(gameManager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("로딩을 마친 참가자가 퇴장해도 경기 모델을 제거한다")
    void clearsMatchWhenReadyParticipantLeaves() {
        // given
        long loadingId = gameManager
                .tryStartGame(100, players, sessionIds, 0)
                .orElseThrow()
                .loadingId();
        gameManager.completeLoading(100, loadingId);

        // when
        Optional<ServerMsg.LoadingCancelled> result = gameManager.cancelLoadingIfParticipantLeft(100);

        // then
        assertThat(result).contains(new ServerMsg.LoadingCancelled(loadingId));
        assertThat(gameManager.currentGame()).isNull();
        assertThat(gameManager.phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    @DisplayName("경기가 시작된 뒤에는 로딩 시간이 지나도 경기 모델을 제거하지 않는다")
    void preservesPlayingMatchAfterLoadingDeadline() {
        // given
        long loadingId = gameManager
                .tryStartGame(100, players, sessionIds, 0)
                .orElseThrow()
                .loadingId();
        gameManager.completeLoading(100, loadingId);
        gameManager.completeLoading(200, loadingId);
        gameManager.startLoadedGame(2_000);
        MiniGame original = gameManager.currentGame();

        // when
        Optional<ServerMsg.LoadingCancelled> result =
                gameManager.cancelLoadingIfTimedOut(LoadingTiming.LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(result).isEmpty();
        assertThat(gameManager.currentGame()).isSameAs(original);
        assertThat(gameManager.phase()).isEqualTo(GamePhase.PLAYING);
    }

    @Test
    @DisplayName("열차 경기에 돌진 피하기의 종료 판정을 적용하지 않는다")
    void doesNotFinishTrainAsDodge() {
        // given
        GameManager train = new GameManager(FixedIndexRandom.pickingTrain());
        long id = train.tryStartGame(100, players, sessionIds, 0).orElseThrow().loadingId();
        sessionIds.forEach(session -> train.completeLoading(session, id));
        train.startLoadedGame(2_000);
        train.playingGame().participantLeftWhilePlaying(players.getLast().id());

        // when
        Optional<ServerMsg.GameResult> finished = train.finishRoundIfReady(false, 2_100);

        // then
        assertThat(finished).isEmpty();
        assertThat(train.phase()).isEqualTo(GamePhase.PLAYING);
    }
}
