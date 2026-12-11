package networkgame.server;

import java.util.List;
import java.util.Optional;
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

    boolean acceptsClientMessage(ClientMsg message) {
        return progress.acceptsClientMessage(message);
    }

    GamePhase phase() {
        return progress.phase();
    }

    Optional<ServerMsg.Start> tryStartGame(long requestedBy, List<PlayerInfo> players) {
        if (!DodgeArena.canStartWith(players.size())) {
            log.info("게임 시작 거절 sessionId={} reason=INVALID_PLAYER_COUNT playerCount={}", requestedBy, players.size());
            return Optional.empty();
        }
        DodgeMatch matchToStart = new DodgeMatch(players);
        if (!progress.startGameFromLobby()) {
            log.debug("게임 시작 무시 sessionId={} reason=PHASE_NOT_LOBBY phase={}", requestedBy, phase());
            return Optional.empty();
        }
        currentMatch = matchToStart;
        log.info("게임 시작 sessionId={} participants={}", requestedBy, currentMatch.participants());
        List<GamePlayerInfo> startingPlayers = currentMatch.participants().stream()
                .map(player -> new GamePlayerInfo(
                        player.playerId(),
                        player.name(),
                        player.character(),
                        player.position().x(),
                        player.position().y()))
                .toList();
        return Optional.of(new ServerMsg.Start(startingPlayers));
    }

    DodgeMatch currentMatch() {
        return currentMatch;
    }
}
