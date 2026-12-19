package networkgame.server.game;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.random.RandomGenerator;
import networkgame.game.MiniGame;
import networkgame.game.MiniGameFactory;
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
    private MiniGame currentGame;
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
        List<MiniGameType> candidates = MiniGameFactory.startableTypes(players.size());
        if (candidates.isEmpty()) {
            log.info("게임 시작 거절 sessionId={} reason=INVALID_PLAYER_COUNT playerCount={}", requestedBy, players.size());
            return Optional.empty();
        }
        MiniGameType gameType = candidates.get(randomGenerator.nextInt(candidates.size()));
        MiniGame matchToStart = MiniGameFactory.create(gameType, players, randomGenerator);
        LoadingRound round = gameProgress.startLoadingFromLobby(sessionIds, nowMillis);
        if (round == null) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", requestedBy, phase());
            return Optional.empty();
        }
        playedGameTypes.clear();
        return Optional.of(registerRound(round, gameType, matchToStart, OptionalLong.of(requestedBy)));
    }

    private ServerMsg.LoadGame registerRound(
            LoadingRound loading, MiniGameType gameType, MiniGame match, OptionalLong requestedBy) {
        currentGame = match;
        playedGameTypes.add(gameType);
        long loadingId = loading.getLoadingId();
        if (requestedBy.isPresent()) {
            log.info(
                    "경기 로딩 승인 sessionId={} source=HOST loadingId={} gameType={} participants={}",
                    requestedBy.getAsLong(),
                    loadingId,
                    gameType,
                    match.startingPlayers());
        } else {
            log.info(
                    "경기 로딩 승인 source=AUTO loadingId={} gameType={} playerCount={}",
                    loadingId,
                    gameType,
                    match.startingPlayers().size());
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
        return Optional.of(new ServerMsg.Start(currentGame.startingPlayers()));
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
        currentGame = null;
        playedGameTypes.clear();
        return Optional.of(new ServerMsg.LoadingCancelled(cancelledRound.getLoadingId()));
    }

    /** 결과 단계로 넘어가는 주기에만 전송할 순위를 반환한다. */
    public Optional<ServerMsg.GameResult> finishRoundIfReady(boolean noJoinedPlayers, long nowMillis) {
        if (shouldAbandonRound(noJoinedPlayers)) {
            log.info("로비 복귀 결정 reason=NO_PLAYERS playerCount=0 phase={}", phase());
            clearMatchAndReturnToLobby();
            return Optional.empty();
        }
        if (phase() != GamePhase.PLAYING) return Optional.empty();
        Optional<ServerMsg.GameResult> result = currentGame.resultIfReady();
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

    public boolean hasResultDisplayEnded(long nowMillis) {
        return phase() == GamePhase.RESULT && nowMillis - resultStartedMillis >= RESULT_DISPLAY_MILLIS;
    }

    /** 결과 표시 시간이 지난 뒤 호출해 다음 경기를 준비하거나 로비로 복귀한다. */
    public PostResultTransition advanceAfterResult(List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        List<MiniGameType> eligible = MiniGameFactory.startableTypes(players.size());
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
        MiniGame nextMatch = MiniGameFactory.create(gameType, players, randomGenerator);
        LoadingRound round = gameProgress.startLoadingFromResult(sessionIds, nowMillis);
        return new LoadNextGame(registerRound(round, gameType, nextMatch, OptionalLong.empty()));
    }

    private void clearMatchAndReturnToLobby() {
        currentGame = null;
        playedGameTypes.clear();
        gameProgress.returnToLobbyAfterMatch();
    }

    public MiniGame playingGame() {
        if (gameProgress.phase() != GamePhase.PLAYING) {
            return null;
        }
        return currentGame;
    }

    public MiniGame currentGame() {
        return currentGame;
    }

    public sealed interface PostResultTransition permits LoadNextGame, ReturnToLobby {}

    public record LoadNextGame(ServerMsg.LoadGame loadGameMessage) implements PostResultTransition {}

    public record ReturnToLobby(ServerMsg.LobbyReturned lobbyReturnedMessage) implements PostResultTransition {}
}
