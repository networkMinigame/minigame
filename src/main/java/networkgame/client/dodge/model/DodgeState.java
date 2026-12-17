package networkgame.client.dodge.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

public final class DodgeState {
    private final Map<Integer, DodgePlayer> players = new LinkedHashMap<>();
    private boolean started;

    public boolean start(List<GamePlayerInfo> startingPlayers) {
        if (started) {
            return false;
        }
        for (GamePlayerInfo player : startingPlayers) {
            players.put(player.id(), DodgePlayer.atStart(player));
        }
        started = true;
        return true;
    }

    public void applyMovement(List<GamePlayerState> movements) {
        for (GamePlayerState movement : movements) {
            players.computeIfPresent(movement.id(), (id, player) -> player.withMovement(movement));
        }
    }

    public void removeByPlayerId(int playerId) {
        players.remove(playerId);
    }

    public List<DodgePlayer> findAll() {
        return List.copyOf(players.values());
    }
}
