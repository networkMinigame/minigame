package networkgame.client.minigame.train.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.GamePlayerState;

/** EDT에서만 변경한다. */
public final class TrainState {
    // 들어온 순서대로 돌려주려고 LinkedHashMap을 쓴다.
    private final Map<Integer, TrainPlayer> trainPlayers = new LinkedHashMap<>();

    public TrainState(List<GamePlayerState> gamePlayerStates) {
        for (GamePlayerState gamePlayerState : gamePlayerStates) {
            trainPlayers.put(gamePlayerState.id(), TrainPlayer.from(gamePlayerState));
        }
    }

    public void moveAll(List<GamePlayerState> gamePlayerStates) {
        for (GamePlayerState gamePlayerState : gamePlayerStates) {
            trainPlayers.computeIfPresent(
                    gamePlayerState.id(), (playerId, trainPlayer) -> trainPlayer.moveTo(gamePlayerState));
        }
    }

    public TrainPlayer findByPlayerId(int playerId) {
        return trainPlayers.get(playerId);
    }

    public List<TrainPlayer> findAll() {
        return List.copyOf(trainPlayers.values());
    }
}
