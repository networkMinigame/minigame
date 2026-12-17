package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PassengerGeneratorTest {
    private static final int SEED_COUNT = 300;

    @Test
    @DisplayName("같은 시드면 같은 배치가 나온다")
    void sameResultForSameSeed() {
        // given
        long seed = 42;

        // when
        List<Passenger> first = PassengerGenerator.generate(new SplittableRandom(seed), TrainCarriage.MAX_PASSENGERS);
        List<Passenger> second = PassengerGenerator.generate(new SplittableRandom(seed), TrainCarriage.MAX_PASSENGERS);

        // then
        assertThat(first).isEqualTo(second);
    }

    @Test
    @DisplayName("무작위 승객 수는 정한 범위 안에 있다")
    void randomCountWithinRange() {
        // given
        List<SplittableRandom> randoms =
                IntStream.range(0, SEED_COUNT).mapToObj(SplittableRandom::new).toList();

        // when
        List<Integer> counts =
                randoms.stream().map(PassengerGenerator::randomCount).toList();

        // then
        assertThat(counts)
                .allSatisfy(count ->
                        assertThat(count).isBetween(TrainCarriage.MIN_PASSENGERS, TrainCarriage.MAX_PASSENGERS));
    }

    @Test
    @DisplayName("요청한 수만큼 승객을 만든다")
    void generatesRequestedCount() {
        // given
        int passengerCount = 17;

        // when
        List<Passenger> passengers = PassengerGenerator.generate(new SplittableRandom(3), passengerCount);

        // then
        assertThat(passengers).hasSize(passengerCount);
    }

    @Test
    @DisplayName("모든 승객의 발 위치는 객차 바닥 영역 안에 있다")
    void allFeetOnFloor() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> allPassengers =
                generatedPassengers.stream().flatMap(List::stream).toList();

        // then
        assertThat(allPassengers)
                .allSatisfy(passenger ->
                        assertThat(TrainCarriage.isOnFloor(passenger.foot())).isTrue());
    }

    @Test
    @DisplayName("승객끼리 최소 간격을 지킨다")
    void keepsMinGapBetweenPassengers() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        double closestGap = generatedPassengers.stream()
                .mapToDouble(PassengerGeneratorTest::closestGap)
                .min()
                .orElseThrow();

        // then
        assertThat(closestGap).isGreaterThanOrEqualTo(TrainCarriage.PASSENGER_MIN_GAP);
    }

    @Test
    @DisplayName("승객 번호는 0부터 겹치지 않게 붙는다")
    void assignsSequentialIds() {
        // given
        SplittableRandom randomGenerator = new SplittableRandom(7);

        // when
        List<Passenger> passengers = PassengerGenerator.generate(randomGenerator, TrainCarriage.MIN_PASSENGERS);

        // then
        assertThat(passengers)
                .extracting(Passenger::id)
                .containsExactlyElementsOf(
                        IntStream.range(0, passengers.size()).boxed().toList());
    }

    @Test
    @DisplayName("승객 모습 번호는 있는 고양이 그림 범위 안에 있다")
    void appearanceWithinCatSprites() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Integer> appearances = generatedPassengers.stream()
                .flatMap(List::stream)
                .map(Passenger::appearance)
                .toList();

        // then
        assertThat(appearances)
                .allSatisfy(appearance ->
                        assertThat(appearance).isBetween(0, TrainCarriage.PASSENGER_APPEARANCE_COUNT - 1));
    }

    private static List<List<Passenger>> generatedForManySeeds() {
        return IntStream.range(0, SEED_COUNT)
                .mapToObj(seed -> PassengerGenerator.generate(new SplittableRandom(seed), TrainCarriage.MAX_PASSENGERS))
                .toList();
    }

    private static double closestGap(List<Passenger> passengers) {
        double closest = Double.MAX_VALUE;
        for (int i = 0; i < passengers.size(); i++) {
            for (int j = i + 1; j < passengers.size(); j++) {
                TrainCarriage.FootPosition first = passengers.get(i).foot();
                TrainCarriage.FootPosition second = passengers.get(j).foot();
                closest = Math.min(closest, Math.hypot(first.x() - second.x(), first.y() - second.y()));
            }
        }
        return closest;
    }
}
