package networkgame.game.train.carriage;

import networkgame.protocol.Direction;

/** 승객이 설 수 있는 한 자리. depthY는 그 자리를 바닥에 내렸을 때의 y다. */
public record PassengerSpot(
        PassengerPlace passengerPlace,
        TrainCarriage.FootPosition footPosition,
        double depthY,
        Direction facingDirection) {}
