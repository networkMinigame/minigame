package networkgame.server.game;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
    private final GameProgress progress = new GameProgress();
    // DispatcherLoop 스레드에서만 뽑으므로 스레드 안전하지 않은 생성기여도 된다.
    private final RandomGenerator random;
    private Round currentMatch;
    private final Set<MiniGameType> playedGames = EnumSet.noneOf(MiniGameType.class);
    private long resultStartedMillis;

    GameManager() {
        this(RandomGenerator.getDefault());
    }

    /** 테스트에서 고른 종류를 고정할 수 있게 무작위 생성기를 주입받는다. */
    public GameManager(RandomGenerator random) {
        this.random = random;
    }

    public boolean acceptsClientMessage(ClientMsg clientMsg) {
        return progress.acceptsClientMessage(clientMsg);
    }

    public GamePhase phase() {
        return progress.phase();
    }

    public Optional<ServerMsg.LoadGame> tryStartGame(
            long requestedBy, List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        List<MiniGameType> candidates = startableTypes(players.size());
        if (candidates.isEmpty()) {
            log.info("게임 시작 거절 sessionId={} reason=INVALID_PLAYER_COUNT playerCount={}", requestedBy, players.size());
            return Optional.empty();
        }
        MiniGameType gameType = candidates.get(random.nextInt(candidates.size()));
        Round matchToStart = createMatch(gameType, players);
        LoadingRound round = progress.startLoadingFromLobby(sessionIds, nowMillis);
        if (round == null) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", requestedBy, phase());
            return Optional.empty();
        }
        playedGames.clear();
        playedGames.add(gameType);
        currentMatch = matchToStart;
        log.info(
                "게임 시작 sessionId={} gameType={} candidates={} participants={}",
                requestedBy,
                gameType,
                candidates,
                currentMatch.game().startingPlayers());
        return Optional.of(new ServerMsg.LoadGame(round.getLoadingId(), gameType));
    }

    public void completeLoading(long sessionId, long loadingId) {
        progress.markReady(sessionId, loadingId);
    }

    public Optional<ServerMsg.Start> startLoadedGame(long nowMillis) {
        if (!progress.startIfLoaded(nowMillis)) {
            return Optional.empty();
        }
        return Optional.of(new ServerMsg.Start(currentMatch.game().startingPlayers()));
    }

    public Optional<ServerMsg.LoadingCancelled> cancelLoadingIfParticipantMissing(
            long nowMillis, List<Long> joinedSessionIds) {
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantMissing(nowMillis, joinedSessionIds);
        return cancelMatch(cancelledRound);
    }

    public Optional<ServerMsg.LoadingCancelled> cancelLoadingIfParticipantLeft(long sessionId) {
        return cancelMatch(progress.cancelLoadingIfParticipantLeft(sessionId));
    }

    public Optional<ServerMsg.LoadingCancelled> cancelLoadingIfTimedOut(long nowMillis) {
        return cancelMatch(progress.cancelLoadingIfTimedOut(nowMillis));
    }

    private Optional<ServerMsg.LoadingCancelled> cancelMatch(LoadingRound cancelledRound) {
        if (cancelledRound == null) {
            return Optional.empty();
        }
        currentMatch = null;
        playedGames.clear();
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

    // 결과가 구현된 돌진 피하기만 생성할 때 종료 판정을 연결한다.
    private record Round(MiniGame game, Supplier<Optional<DodgeMatch>> tryFinishDodge) {}

    private Round createMatch(MiniGameType type, List<PlayerInfo> players) {
        return switch (type) {
            case DODGE -> createDodgeRound(players);
            case TRAIN -> new Round(new TrainMatch(players, random), Optional::empty);
        };
    }

    private Round createDodgeRound(List<PlayerInfo> players) {
        DodgeMatch match = new DodgeMatch(players, random);
        return new Round(match, () -> match.tryFinish().map(outcome -> match));
    }

    /** 돌진 피하기의 종료를 처리하고 최종 상태를 전송할 때만 종료된 경기를 반환한다. */
    public Optional<DodgeMatch> finishDodgeRoundIfReady(boolean noJoinedPlayers, long nowMillis) {
        if (currentMatch == null) {
            return Optional.empty();
        }

        if (phase() == GamePhase.RESULT && noJoinedPlayers) {
            clearMatchAndReturnToLobby();
            return Optional.empty();
        }

        if (phase() != GamePhase.PLAYING) {
            return Optional.empty();
        }
        Optional<DodgeMatch> finished = currentMatch.tryFinishDodge().get();
        if (finished.isEmpty()) {
            return Optional.empty();
        }

        if (noJoinedPlayers && allParticipantsDeparted(finished.get())) {
            clearMatchAndReturnToLobby();
            return Optional.empty();
        }

        progress.enterResultPhase();
        resultStartedMillis = nowMillis;
        return finished;
    }

    private static boolean allParticipantsDeparted(DodgeMatch match) {
        return match.outcome().orElseThrow().reason() == DodgeMatch.FinishReason.ALL_DEPARTED;
    }

    public boolean hasResultDisplayEnded(long nowMillis) {
        return phase() == GamePhase.RESULT && nowMillis - resultStartedMillis >= RESULT_DISPLAY_MILLIS;
    }

    /** 결과 표시 시간이 지난 뒤 호출해 다음 경기를 준비하거나 로비로 복귀한다. */
    public PostResultTransition advanceAfterResult(List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        Optional<MiniGameType> nextGame = chooseRemainingGame(players.size());
        if (nextGame.isEmpty()) {
            return returnPlayersToLobby(players);
        }
        return loadNextGame(nextGame.get(), players, sessionIds, nowMillis);
    }

    private Optional<MiniGameType> chooseRemainingGame(int playerCount) {
        List<MiniGameType> remaining = startableTypes(playerCount).stream()
                .filter(type -> !playedGames.contains(type))
                .toList();
        if (remaining.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(remaining.get(random.nextInt(remaining.size())));
    }

    private ReturnToLobby returnPlayersToLobby(List<PlayerInfo> players) {
        clearMatchAndReturnToLobby();
        return new ReturnToLobby(new ServerMsg.LobbyReturned(players));
    }

    private LoadNextGame loadNextGame(
            MiniGameType gameType, List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        Round nextMatch = createMatch(gameType, players);
        LoadingRound round = progress.startLoadingFromResult(sessionIds, nowMillis);
        currentMatch = nextMatch;
        playedGames.add(gameType);
        return new LoadNextGame(new ServerMsg.LoadGame(round.getLoadingId(), gameType));
    }

    private void clearMatchAndReturnToLobby() {
        currentMatch = null;
        playedGames.clear();
        progress.returnToLobbyAfterMatch();
    }

    public MiniGame playingGame() {
        if (progress.phase() != GamePhase.PLAYING) {
            return null;
        }
        return currentGame();
    }

    public MiniGame currentGame() {
        return currentMatch == null ? null : currentMatch.game();
    }

    public sealed interface PostResultTransition permits LoadNextGame, ReturnToLobby {}

    public record LoadNextGame(ServerMsg.LoadGame message) implements PostResultTransition {}

    public record ReturnToLobby(ServerMsg.LobbyReturned message) implements PostResultTransition {}
}
