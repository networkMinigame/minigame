package networkgame.client.screen.dodge.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;

public final class DodgeState {
    private final Map<Integer, DodgePlayer> dodgePlayers = new LinkedHashMap<>();
    private boolean started;
    private List<DogState> dogStates = List.of();

    /** 매 메시지가 전체 목록이므로 빠진 ID와 종료된 예고를 함께 제거한다. */
    public void replaceDogs(List<DogState> currentDogs) {
        if (started) {
            dogStates = List.copyOf(currentDogs);
        }
    }

    public List<DogState> dogs() {
        return dogStates;
    }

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

    public void applyPlayerStates(List<GamePlayerState> gamePlayerStates) {
        for (GamePlayerState gamePlayerState : gamePlayerStates) {
            dodgePlayers.computeIfPresent(
                    gamePlayerState.id(), (playerId, dodgePlayer) -> dodgePlayer.withGameState(gamePlayerState));
        }
    }

    public void removeByPlayerId(int playerId) {
        dodgePlayers.remove(playerId);
    }

    public DodgePlayer findPlayer(int playerId) {
        return dodgePlayers.get(playerId);
    }

    public List<DodgePlayer> players() {
        return List.copyOf(dodgePlayers.values());
    }
}
