package networkgame.client.minigame.train.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

/** EDT에서만 변경한다. */
public final class TrainState {
    // 들어온 순서대로 돌려주려고 LinkedHashMap을 쓴다.
    private final Map<Integer, TrainPlayer> trainPlayers = new LinkedHashMap<>();
    private boolean started;

    public boolean start(List<GamePlayerInfo> startingPlayers) {
        if (started) {
            return false;
        }
        for (int startOrder = 0; startOrder < startingPlayers.size(); startOrder++) {
            GamePlayerInfo startingPlayer = startingPlayers.get(startOrder);
            trainPlayers.put(startingPlayer.id(), TrainPlayer.atStart(startingPlayer, startOrder));
        }
        started = true;
        return true;
    }

    public void moveAll(List<GamePlayerState> gamePlayerStates) {
        for (GamePlayerState gamePlayerState : gamePlayerStates) {
            trainPlayers.computeIfPresent(
                    gamePlayerState.id(), (playerId, trainPlayer) -> trainPlayer.moveTo(gamePlayerState));
        }
    }

    public void removeByPlayerId(int playerId) {
        trainPlayers.remove(playerId);
    }

    public TrainPlayer findByPlayerId(int playerId) {
        return trainPlayers.get(playerId);
    }

    public List<TrainPlayer> findAll() {
        return List.copyOf(trainPlayers.values());
    }
}
