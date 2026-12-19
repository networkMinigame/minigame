package networkgame.game.train;

import networkgame.protocol.Direction;

/** depthY는 승객을 바닥에 내렸을 때의 y로, 화면이 크기와 그리는 순서를 정할 때 쓴다. */
public record Passenger(
        int id,
        int appearance,
        PassengerPlace place,
        TrainCarriage.FootPosition foot,
        double depthY,
        Direction facingDirection) {}
