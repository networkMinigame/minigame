package networkgame.game.train;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

final class PassengerGenerator {
    private static final int MAX_ATTEMPTS_PER_PASSENGER = 1_000;

    private PassengerGenerator() {}

    static int randomCount(RandomGenerator randomGenerator) {
        return randomGenerator.nextInt(TrainCarriage.MIN_PASSENGERS, TrainCarriage.MAX_PASSENGERS + 1);
    }

    static List<Passenger> generate(RandomGenerator randomGenerator, int passengerCount) {
        SpotPicker spotPicker = new SpotPicker(randomGenerator);
        List<Passenger> passengers = new ArrayList<>(passengerCount);
        for (int id = 0; id < passengerCount; id++) {
            PassengerSpot spot = findFreeSpot(spotPicker, passengers);
            spotPicker.take(spot);
            passengers.add(spot.toPassenger(id, randomAppearance(randomGenerator)));
        }
        return List.copyOf(passengers);
    }

    private static PassengerSpot findFreeSpot(SpotPicker spotPicker, List<Passenger> placedPassengers) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS_PER_PASSENGER; attempt++) {
            PassengerSpot candidate = spotPicker.nextCandidate();
            if (staysMostlyVisible(candidate, placedPassengers)) {
                return candidate;
            }
        }
        throw new IllegalStateException("승객 " + placedPassengers.size() + "마리 뒤로 빈자리를 찾지 못했습니다.");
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
}
