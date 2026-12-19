package networkgame.game.train.carriage;

import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.random.RandomGenerator;
import networkgame.protocol.Direction;

/** 승객이 설 수 있는 연속된 영역. 발 x는 구간 중 하나에서, 발 y는 범위에서 뽑는다. */
public record PlaceArea(
        PassengerPlace passengerPlace,
        List<TrainCarriage.XSpan> xSpans,
        double minFootY,
        double maxFootY,
        DoubleUnaryOperator depthYOfFootY,
        List<Direction> facings) {

    public PassengerSpot randomSpot(RandomGenerator randomGenerator) {
        TrainCarriage.XSpan span = xSpans.get(randomGenerator.nextInt(xSpans.size()));
        double footX = between(randomGenerator, span.minX(), span.maxX());
        double footY = between(randomGenerator, minFootY, maxFootY);
        double depthY = depthYOfFootY.applyAsDouble(footY);
        Direction facing = facings.get(randomGenerator.nextInt(facings.size()));
        return new PassengerSpot(passengerPlace, new TrainCarriage.FootPosition(footX, footY), depthY, facing);
    }

    public boolean contains(TrainCarriage.FootPosition foot) {
        boolean onAnySpan = xSpans.stream().anyMatch(span -> span.contains(foot.x()));
        return onAnySpan && foot.y() >= minFootY && foot.y() <= maxFootY;
    }

    // 창틀처럼 발 y가 하나뿐인 영역도 있어, 최소와 최대가 같으면 예외를 내는 nextDouble(min, max)를 쓰지 않는다.
    private static double between(RandomGenerator randomGenerator, double min, double max) {
        return min + randomGenerator.nextDouble() * (max - min);
    }
}
