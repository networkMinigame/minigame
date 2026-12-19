package networkgame.server.game;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import networkgame.game.MiniGame;
import networkgame.game.dodge.DodgeArena;
import networkgame.game.dodge.DodgeMatch;
import networkgame.game.train.TrainMatch;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 상태 변경은 DispatcherLoop 스레드에서만 수행한다. */
public final class GameManager {
    private static final Logger log = LoggerFactory.getLogger(GameManager.class);
    private static final long RESULT_DISPLAY_MILLIS = 5_000;
    private final GameProgress gameProgress = new GameProgress();
    // DispatcherLoop 스레드에서만 뽑으므로 스레드 안전하지 않은 생성기여도 된다.
    private final RandomGenerator randomGenerator;
    private Round currentRound;
    private final Set<MiniGameType> playedGameTypes = EnumSet.noneOf(MiniGameType.class);
    private long resultStartedMillis;

    GameManager() {
        this(RandomGenerator.getDefault());
    }

    /** 테스트에서 고른 종류를 고정할 수 있게 무작위 생성기를 주입받는다. */
    public GameManager(RandomGenerator randomGenerator) {
        this.randomGenerator = randomGenerator;
    }

    public boolean acceptsClientMessage(ClientMsg clientMsg) {
        return gameProgress.acceptsClientMessage(clientMsg);
    }

    public GamePhase phase() {
        return gameProgress.phase();
    }

    public Optional<ServerMsg.LoadGame> tryStartGame(
            long requestedBy, List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        List<MiniGameType> candidates = startableTypes(players.size());
        if (candidates.isEmpty()) {
            log.info("게임 시작 거절 sessionId={} reason=INVALID_PLAYER_COUNT playerCount={}", requestedBy, players.size());
            return Optional.empty();
        }
        MiniGameType gameType = candidates.get(randomGenerator.nextInt(candidates.size()));
        Round matchToStart = createMatch(gameType, players);
        LoadingRound round = gameProgress.startLoadingFromLobby(sessionIds, nowMillis);
        if (round == null) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", requestedBy, phase());
            return Optional.empty();
        }
        playedGameTypes.clear();
        return Optional.of(registerRound(round, gameType, matchToStart, OptionalLong.of(requestedBy)));
    }

    private ServerMsg.LoadGame registerRound(
            LoadingRound loading, MiniGameType gameType, Round match, OptionalLong requestedBy) {
        currentRound = match;
        playedGameTypes.add(gameType);
        long loadingId = loading.getLoadingId();
        if (requestedBy.isPresent()) {
            log.info(
                    "경기 로딩 승인 sessionId={} source=HOST loadingId={} gameType={} participants={}",
                    requestedBy.getAsLong(),
                    loadingId,
                    gameType,
                    match.miniGame().startingPlayers());
        } else {
            log.info(
                    "경기 로딩 승인 source=AUTO loadingId={} gameType={} playerCount={}",
                    loadingId,
                    gameType,
                    match.miniGame().startingPlayers().size());
        }
        return new ServerMsg.LoadGame(loadingId, gameType);
    }

    public void completeLoading(long sessionId, long loadingId) {
        gameProgress.markReady(sessionId, loadingId);
    }

    public Optional<ServerMsg.Start> startLoadedGame(long nowMillis) {
        if (!gameProgress.startIfLoaded(nowMillis)) {
            return Optional.empty();
        }
        return Optional.of(new ServerMsg.Start(currentRound.miniGame().startingPlayers()));
    }

    public Optional<ServerMsg.LoadingCancelled> cancelLoadingIfParticipantMissing(
            long nowMillis, List<Long> joinedSessionIds) {
        LoadingRound cancelledRound = gameProgress.cancelLoadingIfParticipantMissing(nowMillis, joinedSessionIds);
        return cancelMatch(cancelledRound);
    }

    public Optional<ServerMsg.LoadingCancelled> cancelLoadingIfParticipantLeft(long sessionId) {
        return cancelMatch(gameProgress.cancelLoadingIfParticipantLeft(sessionId));
    }

    public Optional<ServerMsg.LoadingCancelled> cancelLoadingIfTimedOut(long nowMillis) {
        return cancelMatch(gameProgress.cancelLoadingIfTimedOut(nowMillis));
    }

    private Optional<ServerMsg.LoadingCancelled> cancelMatch(LoadingRound cancelledRound) {
        if (cancelledRound == null) {
            return Optional.empty();
        }
        currentRound = null;
        playedGameTypes.clear();
        return Optional.of(new ServerMsg.LoadingCancelled(cancelledRound.getLoadingId()));
    }

    /** 이 인원으로 시작할 수 있는 종류를 선언 순서대로 반환한다. */
    static List<MiniGameType> startableTypes(int playerCount) {
        return Arrays.stream(MiniGameType.values())
                .filter(type -> canStartWith(type, playerCount))
                .toList();
    }

    private static boolean canStartWith(MiniGameType type, int playerCount) {
        return switch (type) {
            case DODGE -> DodgeArena.canStartWith(playerCount);
            case TRAIN -> TrainCarriage.canStartWith(playerCount);
        };
    }

    private record Round(
            MiniGame miniGame,
            Supplier<Optional<ServerMsg.GameResult>> tryFinish,
            BiConsumer<Integer, Integer> submitTrainCount) {}

    private Round createMatch(MiniGameType type, List<PlayerInfo> players) {
        return switch (type) {
            case DODGE -> createDodgeRound(players);
            case TRAIN -> createTrainRound(players);
        };
    }

    private Round createDodgeRound(List<PlayerInfo> players) {
        DodgeMatch dodgeMatch = new DodgeMatch(players, randomGenerator);
        return new Round(
                dodgeMatch,
                () -> finishDodgeIfReady(dodgeMatch),
                (playerId, count) -> log.debug("열차 답안 무시 playerId={} reason=WRONG_GAME gameType=DODGE", playerId));
    }

    private Round createTrainRound(List<PlayerInfo> players) {
        TrainMatch trainMatch = new TrainMatch(players, randomGenerator);
        return new Round(trainMatch, () -> trainResultIfTimeUp(trainMatch), trainMatch::submitCount);
    }

    void submitTrainCount(int playerId, int count) {
        if (phase() == GamePhase.PLAYING) currentRound.submitTrainCount().accept(playerId, count);
    }

    /** 결과 단계로 넘어가는 주기에만 전송할 순위를 반환한다. */
    public Optional<ServerMsg.GameResult> finishRoundIfReady(boolean noJoinedPlayers, long nowMillis) {
        if (shouldAbandonRound(noJoinedPlayers)) {
            log.info("로비 복귀 결정 reason=NO_PLAYERS playerCount=0 phase={}", phase());
            clearMatchAndReturnToLobby();
            return Optional.empty();
        }
        if (phase() != GamePhase.PLAYING) return Optional.empty();
        Optional<ServerMsg.GameResult> result = currentRound.tryFinish().get();
        if (result.isPresent()) startResultDisplay(nowMillis);
        return result;
    }

    private boolean shouldAbandonRound(boolean noJoinedPlayers) {
        return noJoinedPlayers && (phase() == GamePhase.PLAYING || phase() == GamePhase.RESULT);
    }

    private void startResultDisplay(long nowMillis) {
        gameProgress.enterResultPhase();
        resultStartedMillis = nowMillis;
    }

    private static Optional<ServerMsg.GameResult> finishDodgeIfReady(DodgeMatch dodge) {
        return dodge.tryFinish().map(outcome -> {
            log.info("돌진 피하기 경기 종료 reason={}", outcome.finishReason());
            return new ServerMsg.GameResult(MiniGameType.DODGE, dodge.standings());
        });
    }

    private static Optional<ServerMsg.GameResult> trainResultIfTimeUp(TrainMatch train) {
        if (!train.isTimeUp()) return Optional.empty();
        return Optional.of(new ServerMsg.GameResult(MiniGameType.TRAIN, train.standings()));
    }

    public boolean hasResultDisplayEnded(long nowMillis) {
        return phase() == GamePhase.RESULT && nowMillis - resultStartedMillis >= RESULT_DISPLAY_MILLIS;
    }

    /** 결과 표시 시간이 지난 뒤 호출해 다음 경기를 준비하거나 로비로 복귀한다. */
    public PostResultTransition advanceAfterResult(List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        List<MiniGameType> eligible = startableTypes(players.size());
        List<MiniGameType> remaining = eligible.stream()
                .filter(type -> !playedGameTypes.contains(type))
                .toList();
        if (remaining.isEmpty()) {
            String reason = eligible.isEmpty() ? "NO_ELIGIBLE_GAME" : "ALL_PLAYED";
            log.info("로비 복귀 결정 reason={} playerCount={}", reason, players.size());
            return returnPlayersToLobby(players);
        }
        MiniGameType nextGame = remaining.get(randomGenerator.nextInt(remaining.size()));
        return loadNextGame(nextGame, players, sessionIds, nowMillis);
    }

    private ReturnToLobby returnPlayersToLobby(List<PlayerInfo> players) {
        clearMatchAndReturnToLobby();
        return new ReturnToLobby(new ServerMsg.LobbyReturned(players));
    }

    private LoadNextGame loadNextGame(
            MiniGameType gameType, List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        Round nextMatch = createMatch(gameType, players);
        LoadingRound round = gameProgress.startLoadingFromResult(sessionIds, nowMillis);
        return new LoadNextGame(registerRound(round, gameType, nextMatch, OptionalLong.empty()));
    }

    private void clearMatchAndReturnToLobby() {
        currentRound = null;
        playedGameTypes.clear();
        gameProgress.returnToLobbyAfterMatch();
    }

    public MiniGame playingGame() {
        if (gameProgress.phase() != GamePhase.PLAYING) {
            return null;
        }
        return currentGame();
    }

    public MiniGame currentGame() {
        return currentRound == null ? null : currentRound.miniGame();
    }

    public sealed interface PostResultTransition permits LoadNextGame, ReturnToLobby {}

    public record LoadNextGame(ServerMsg.LoadGame loadGameMessage) implements PostResultTransition {}

    public record ReturnToLobby(ServerMsg.LobbyReturned lobbyReturnedMessage) implements PostResultTransition {}
}
