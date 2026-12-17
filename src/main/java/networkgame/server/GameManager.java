package networkgame.server;

import java.util.List;
import java.util.Optional;
import networkgame.game.MiniGame;
import networkgame.game.dodge.DodgeArena;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 상태 변경은 DispatcherLoop 스레드에서만 수행한다. */
final class GameManager {
    private static final Logger log = LoggerFactory.getLogger(GameManager.class);
    private final GameProgress progress = new GameProgress();
    private DodgeMatch currentMatch;

    boolean acceptsClientMessage(ClientMsg clientMsg) {
        return progress.acceptsClientMessage(clientMsg);
    }

    GamePhase phase() {
        return progress.phase();
    }

    Optional<ServerMsg.LoadGame> tryStartGame(
            long requestedBy, List<PlayerInfo> players, List<Long> sessionIds, long nowMillis) {
        if (hasInvalidPlayerCount(players)) {
            log.info("게임 시작 거절 sessionId={} reason=INVALID_PLAYER_COUNT playerCount={}", requestedBy, players.size());
            return Optional.empty();
        }
        DodgeMatch matchToStart = new DodgeMatch(players);
        LoadingRound round = progress.startLoadingFromLobby(sessionIds, nowMillis);
        if (round == null) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", requestedBy, phase());
            return Optional.empty();
        }
        currentMatch = matchToStart;
        log.info("게임 시작 sessionId={} participants={}", requestedBy, currentMatch.participants());
        return Optional.of(new ServerMsg.LoadGame(round.getLoadingId()));
    }

    void completeLoading(long sessionId, long loadingId) {
        progress.markReady(sessionId, loadingId);
    }

    Optional<ServerMsg.Start> startLoadedGame(long nowMillis) {
        if (!progress.startIfLoaded(nowMillis)) {
            return Optional.empty();
        }
        return Optional.of(toStartMessage(currentMatch));
    }

    Optional<ServerMsg.LoadingCancelled> cancelLoadingIfParticipantMissing(
            long nowMillis, List<Long> joinedSessionIds) {
        LoadingRound cancelledRound = progress.cancelLoadingIfParticipantMissing(nowMillis, joinedSessionIds);
        return cancelMatch(cancelledRound);
    }

    Optional<ServerMsg.LoadingCancelled> cancelLoadingIfParticipantLeft(long sessionId) {
        return cancelMatch(progress.cancelLoadingIfParticipantLeft(sessionId));
    }

    Optional<ServerMsg.LoadingCancelled> cancelLoadingIfTimedOut(long nowMillis) {
        return cancelMatch(progress.cancelLoadingIfTimedOut(nowMillis));
    }

    private Optional<ServerMsg.LoadingCancelled> cancelMatch(LoadingRound cancelledRound) {
        if (cancelledRound == null) {
            return Optional.empty();
        }
        currentMatch = null;
        return Optional.of(new ServerMsg.LoadingCancelled(cancelledRound.getLoadingId()));
    }

    private boolean hasInvalidPlayerCount(List<PlayerInfo> players) {
        return !DodgeArena.canStartWith(players.size());
    }

    private ServerMsg.Start toStartMessage(DodgeMatch match) {
        List<GamePlayerInfo> startingPlayers = match.participants().stream()
                .map(player -> new GamePlayerInfo(
                        player.playerId(),
                        player.name(),
                        player.character(),
                        player.position().x(),
                        player.position().y()))
                .toList();
        return new ServerMsg.Start(startingPlayers);
    }

    MiniGame playingGame() {
        if (progress.phase() != GamePhase.PLAYING) {
            return null;
        }
        return currentMatch;
    }

    MiniGame currentGame() {
        return currentMatch;
    }
}
