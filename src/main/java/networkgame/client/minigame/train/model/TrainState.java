package networkgame.client.minigame.train.model;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PassengerState;
import networkgame.protocol.PlayerPassengers;

/** EDT에서만 변경한다. */
public final class TrainState {
    // 들어온 순서대로 돌려주려고 LinkedHashMap을 쓴다.
    private final Map<Integer, TrainPlayer> trainPlayers = new LinkedHashMap<>();
    private final Map<Integer, List<PassengerState>> passengersByPlayerId = new HashMap<>();
    private boolean started;
    private int localCount;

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

    public void placePassengers(List<PlayerPassengers> playerPassengers) {
        for (PlayerPassengers placed : playerPassengers) {
            passengersByPlayerId.put(placed.playerId(), placed.passengers());
        }
    }

    /** 승객 배치를 아직 받지 못한 참가자는 빈 목록이다. */
    public List<PassengerState> passengersOf(int playerId) {
        return passengersByPlayerId.getOrDefault(playerId, List.of());
    }

    public void countUp() {
        localCount++;
    }

    /** 0 아래로는 내려가지 않는다. */
    public void countDown() {
        localCount = Math.max(0, localCount - 1);
    }

    /** 이 클라이언트의 참가자가 센 승객 수다. */
    public int localCount() {
        return localCount;
    }

    public void removeByPlayerId(int playerId) {
        trainPlayers.remove(playerId);
        passengersByPlayerId.remove(playerId);
    }

    public TrainPlayer findByPlayerId(int playerId) {
        return trainPlayers.get(playerId);
    }

    public List<TrainPlayer> findAll() {
        return List.copyOf(trainPlayers.values());
    }
}
