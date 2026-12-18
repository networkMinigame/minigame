package networkgame.client.dodge.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

public final class DodgeState {
    private final Map<Integer, DodgePlayer> dodgePlayers = new LinkedHashMap<>();
    private boolean started;

    public boolean start(List<GamePlayerInfo> startingPlayers) {
        if (started) {
            return false;
        }
        for (GamePlayerInfo startingPlayer : startingPlayers) {
            dodgePlayers.put(startingPlayer.id(), DodgePlayer.atStart(startingPlayer));
        }
        started = true;
        return true;
    }

    public void applyMovement(List<GamePlayerState> gamePlayerStates) {
        for (GamePlayerState gamePlayerState : gamePlayerStates) {
            dodgePlayers.computeIfPresent(
                    gamePlayerState.id(), (playerId, dodgePlayer) -> dodgePlayer.withMovement(gamePlayerState));
        }
    }

    public void removeByPlayerId(int playerId) {
        dodgePlayers.remove(playerId);
    }

    public List<DodgePlayer> findAll() {
        return List.copyOf(dodgePlayers.values());
    }
}
