package networkgame.game.train;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.protocol.Direction;

final class PassengerGenerator {
    private static final int MAX_ATTEMPTS_PER_PASSENGER = 1_000;
    private static final Direction[] FACING_DIRECTIONS = Direction.values();

    private PassengerGenerator() {}

    static int randomCount(RandomGenerator randomGenerator) {
        return randomGenerator.nextInt(TrainCarriage.MIN_PASSENGERS, TrainCarriage.MAX_PASSENGERS + 1);
    }

    static List<Passenger> generate(RandomGenerator randomGenerator, int passengerCount) {
        List<Passenger> passengers = new ArrayList<>(passengerCount);
        for (int id = 0; id < passengerCount; id++) {
            TrainCarriage.FootPosition foot = findFreeFootPosition(randomGenerator, passengers);
            double aisleDepthY = foot.y();
            passengers.add(new Passenger(
                    id, randomAppearance(randomGenerator), foot, aisleDepthY, randomFacingDirection(randomGenerator)));
        }
        return List.copyOf(passengers);
    }

    private static TrainCarriage.FootPosition findFreeFootPosition(
            RandomGenerator randomGenerator, List<Passenger> placedPassengers) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS_PER_PASSENGER; attempt++) {
            TrainCarriage.FootPosition candidate = randomFootOnFloor(randomGenerator);
            if (staysMostlyVisible(candidate, placedPassengers)) {
                return candidate;
            }
        }
        throw new IllegalStateException("승객 " + placedPassengers.size() + "마리 뒤로 빈자리를 찾지 못했습니다.");
    }

    private static TrainCarriage.FootPosition randomFootOnFloor(RandomGenerator randomGenerator) {
        return new TrainCarriage.FootPosition(
                randomGenerator.nextDouble(TrainCarriage.FLOOR_MIN_X, TrainCarriage.FLOOR_MAX_X),
                randomGenerator.nextDouble(TrainCarriage.FLOOR_MIN_Y, TrainCarriage.FLOOR_MAX_Y));
    }

    private static boolean staysMostlyVisible(TrainCarriage.FootPosition candidate, List<Passenger> placedPassengers) {
        double aisleDepthY = candidate.y();
        Rectangle2D candidateBounds = TrainPerspective.passengerBounds(candidate, aisleDepthY);
        return placedPassengers.stream()
                .map(placed -> TrainPerspective.passengerBounds(placed.foot(), placed.depthY()))
                .allMatch(placedBounds -> overlapsAtMostAllowed(candidateBounds, placedBounds));
    }

    private static boolean overlapsAtMostAllowed(Rectangle2D first, Rectangle2D second) {
        double smallerArea = Math.min(area(first), area(second));
        return overlapArea(first, second) <= TrainCarriage.PASSENGER_MAX_OVERLAP_RATIO * smallerArea;
    }

    private static double overlapArea(Rectangle2D first, Rectangle2D second) {
        Rectangle2D overlap = first.createIntersection(second);
        return overlap.isEmpty() ? 0 : area(overlap);
    }

    private static double area(Rectangle2D bounds) {
        return bounds.getWidth() * bounds.getHeight();
    }

    private static int randomAppearance(RandomGenerator randomGenerator) {
        return randomGenerator.nextInt(TrainCarriage.PASSENGER_APPEARANCE_COUNT);
    }

    private static Direction randomFacingDirection(RandomGenerator randomGenerator) {
        return FACING_DIRECTIONS[randomGenerator.nextInt(FACING_DIRECTIONS.length)];
    }
}
