package networkgame.client.dodge.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.GamePlayerInfo;

public final class DodgeState {
    private final Map<Integer, GamePlayerInfo> players = new LinkedHashMap<>();
    private boolean started;

    public boolean start(List<GamePlayerInfo> startingPlayers) {
        if (started) {
            return false;
        }
        for (GamePlayerInfo player : startingPlayers) {
            players.put(player.id(), player);
        }
        started = true;
        return true;
    }

    public void removeByPlayerId(int playerId) {
        players.remove(playerId);
    }

    public List<GamePlayerInfo> findAll() {
        return List.copyOf(players.values());
    }
}
