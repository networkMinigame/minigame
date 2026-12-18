package networkgame.client.dodge.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;

public final class DodgeState {
    private final Map<Integer, GamePlayerInfo> players = new LinkedHashMap<>();
    private boolean started;
    private List<DogState> dogs = List.of();

    /** 매 메시지가 전체 목록이므로 빠진 ID와 종료된 예고를 함께 제거한다. */
    public void replaceDogs(List<DogState> currentDogs) {
        if (started) {
            dogs = List.copyOf(currentDogs);
        }
    }

    public List<DogState> dogs() {
        return dogs;
    }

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

    public List<GamePlayerInfo> players() {
        return List.copyOf(players.values());
    }
}
