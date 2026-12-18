package networkgame.game.train;

import networkgame.protocol.Direction;

public record Passenger(int id, int appearance, TrainCarriage.FootPosition foot, Direction facingDirection) {}
