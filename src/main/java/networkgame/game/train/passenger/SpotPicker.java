package networkgame.game.train.passenger;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.game.train.carriage.PassengerPlace;
import networkgame.game.train.carriage.PassengerSpot;
import networkgame.game.train.carriage.PlaceArea;
import networkgame.game.train.carriage.TrainCarriage;

/** 승객 한 무리를 만드는 동안 남은 좌석을 기억하며 자리 후보를 뽑는다. */
final class SpotPicker {
    // 승객 자리마다 이 확률로 바닥을 고르고, 나머지는 바닥 밖 자리 종류를 고르게 고른다.
    private static final double FLOOR_PICK_RATIO = 0.5;

    private static final List<PlaceArea> OFF_FLOOR_AREAS =
            List.of(TrainCarriage.WINDOW_AREA, TrainCarriage.RACK_AREA, TrainCarriage.AIR_AREA);
    // 좌석도 바닥 밖 자리 종류 하나라 다른 영역과 같은 확률로 고른다.
    private static final int OFF_FLOOR_KIND_COUNT = OFF_FLOOR_AREAS.size() + 1;

    private final RandomGenerator randomGenerator;
    private final List<PassengerSpot> availablePassengerSpots = new ArrayList<>(TrainCarriage.SEATS);

    SpotPicker(RandomGenerator randomGenerator) {
        this.randomGenerator = randomGenerator;
    }

    PassengerSpot nextCandidate() {
        if (picksFloor()) {
            return TrainCarriage.FLOOR_AREA.randomSpot(randomGenerator);
        }
        if (picksSeat()) {
            return availablePassengerSpots.get(randomGenerator.nextInt(availablePassengerSpots.size()));
        }
        PlaceArea offFloorArea = OFF_FLOOR_AREAS.get(randomGenerator.nextInt(OFF_FLOOR_AREAS.size()));
        return offFloorArea.randomSpot(randomGenerator);
    }

    void take(PassengerSpot spot) {
        if (spot.passengerPlace() == PassengerPlace.SEAT) {
            availablePassengerSpots.remove(spot);
        }
    }

    private boolean picksFloor() {
        return randomGenerator.nextDouble() < FLOOR_PICK_RATIO;
    }

    private boolean picksSeat() {
        return !availablePassengerSpots.isEmpty() && randomGenerator.nextInt(OFF_FLOOR_KIND_COUNT) == 0;
    }
}
