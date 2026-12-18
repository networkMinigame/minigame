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
        List<PassengerSpot> freeSeats = new ArrayList<>(TrainCarriage.SEATS);
        for (int id = 0; id < passengerCount; id++) {
            PassengerSpot spot = findFreeSpot(randomGenerator, passengers, freeSeats);
            freeSeats.remove(spot);
            passengers.add(
                    new Passenger(id, randomAppearance(randomGenerator), spot.foot(), spot.depthY(), spot.facing()));
        }
        return List.copyOf(passengers);
    }

    private static PassengerSpot findFreeSpot(
            RandomGenerator randomGenerator, List<Passenger> placedPassengers, List<PassengerSpot> freeSeats) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS_PER_PASSENGER; attempt++) {
            PassengerSpot candidate = randomSpot(randomGenerator, freeSeats);
            if (staysMostlyVisible(candidate, placedPassengers)) {
                return candidate;
            }
        }
        throw new IllegalStateException("승객 " + placedPassengers.size() + "마리 뒤로 빈자리를 찾지 못했습니다.");
    }

    private static PassengerSpot randomSpot(RandomGenerator randomGenerator, List<PassengerSpot> freeSeats) {
        if (picksFloor(randomGenerator, freeSeats)) {
            return randomFloorSpot(randomGenerator);
        }
        return freeSeats.get(randomGenerator.nextInt(freeSeats.size()));
    }

    private static boolean picksFloor(RandomGenerator randomGenerator, List<PassengerSpot> freeSeats) {
        return freeSeats.isEmpty() || randomGenerator.nextDouble() < TrainCarriage.FLOOR_PICK_RATIO;
    }

    private static PassengerSpot randomFloorSpot(RandomGenerator randomGenerator) {
        TrainCarriage.FootPosition foot = new TrainCarriage.FootPosition(
                randomGenerator.nextDouble(TrainCarriage.FLOOR_MIN_X, TrainCarriage.FLOOR_MAX_X),
                randomGenerator.nextDouble(TrainCarriage.FLOOR_MIN_Y, TrainCarriage.FLOOR_MAX_Y));
        double floorDepthY = foot.y();
        return new PassengerSpot(foot, floorDepthY, randomFacingDirection(randomGenerator));
    }

    private static boolean staysMostlyVisible(PassengerSpot candidate, List<Passenger> placedPassengers) {
        Rectangle2D candidateBounds = TrainPerspective.passengerBounds(candidate.foot(), candidate.depthY());
        return placedPassengers.stream()
                .map(placed -> TrainPerspective.passengerBounds(placed.foot(), placed.depthY()))
                .allMatch(placedBounds -> TrainPerspective.overlapRatio(candidateBounds, placedBounds)
                        <= TrainCarriage.PASSENGER_MAX_OVERLAP_RATIO);
    }

    private static int randomAppearance(RandomGenerator randomGenerator) {
        return randomGenerator.nextInt(TrainCarriage.PASSENGER_APPEARANCE_COUNT);
    }

    private static Direction randomFacingDirection(RandomGenerator randomGenerator) {
        return FACING_DIRECTIONS[randomGenerator.nextInt(FACING_DIRECTIONS.length)];
    }
}
