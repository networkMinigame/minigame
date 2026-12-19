package networkgame.protocol;

import java.util.List;

/** 한 참가자의 객차에 있는 승객 전원이다. */
public record PlayerPassengers(int playerId, List<PassengerState> passengers) {
    public PlayerPassengers {
        passengers = List.copyOf(passengers);
    }
}
