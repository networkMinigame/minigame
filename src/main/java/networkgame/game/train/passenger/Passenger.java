package networkgame.game.train.passenger;

import networkgame.game.train.carriage.PassengerPlace;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.Direction;

/** depthY는 승객을 바닥에 내렸을 때의 y로, 화면이 크기와 그리는 순서를 정할 때 쓴다. */
public record Passenger(
        int id,
        int appearance,
        PassengerPlace passengerPlace,
        TrainCarriage.FootPosition footPosition,
        double depthY,
        Direction facingDirection) {}
