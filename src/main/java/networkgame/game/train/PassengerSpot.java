package networkgame.game.train;

import networkgame.protocol.Direction;

/** 승객이 설 수 있는 한 자리. depthY는 그 자리를 바닥에 내렸을 때의 y다. */
public record PassengerSpot(PassengerPlace place, TrainCarriage.FootPosition foot, double depthY, Direction facing) {

    Passenger toPassenger(int id, int appearance) {
        return new Passenger(id, appearance, place, foot, depthY, facing);
    }
}
