package networkgame.game.train.passenger;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.game.train.carriage.PassengerSpot;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.carriage.TrainPerspective;

public final class PassengerGenerator {
    static final int MIN_PASSENGERS = 15;
    static final int MAX_PASSENGERS = 20;

    // 두 승객 그림이 겹친 넓이는 작은 쪽 그림 넓이의 이 비율까지 허락한다.
    // 바닥 y 570~650에 20마리를 3,000번 배치해 실패가 없던 비율이다.
    static final double PASSENGER_MAX_OVERLAP_RATIO = 0.5;

    private static final int MAX_ATTEMPTS_PER_PASSENGER = 1_000;

    private PassengerGenerator() {}

    public static int randomCount(RandomGenerator randomGenerator) {
        return randomGenerator.nextInt(MIN_PASSENGERS, MAX_PASSENGERS + 1);
    }

    public static List<Passenger> generate(RandomGenerator randomGenerator, int passengerCount) {
        SpotPicker spotPicker = new SpotPicker(randomGenerator);
        List<Passenger> passengers = new ArrayList<>(passengerCount);
        for (int id = 0; id < passengerCount; id++) {
            PassengerSpot spot = findFreeSpot(spotPicker, passengers);
            spotPicker.take(spot);
            passengers.add(passengerAt(spot, id, randomAppearance(randomGenerator)));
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
        Rectangle2D candidateBounds = TrainPerspective.passengerBounds(candidate.footPosition(), candidate.depthY());
        return placedPassengers.stream()
                .map(placed -> TrainPerspective.passengerBounds(placed.footPosition(), placed.depthY()))
                .allMatch(placedBounds ->
                        TrainPerspective.overlapRatio(candidateBounds, placedBounds) <= PASSENGER_MAX_OVERLAP_RATIO);
    }

    private static Passenger passengerAt(PassengerSpot spot, int id, int appearance) {
        return new Passenger(
                id, appearance, spot.passengerPlace(), spot.footPosition(), spot.depthY(), spot.facingDirection());
    }

    private static int randomAppearance(RandomGenerator randomGenerator) {
        return randomGenerator.nextInt(TrainCarriage.PASSENGER_APPEARANCE_COUNT);
    }
}
