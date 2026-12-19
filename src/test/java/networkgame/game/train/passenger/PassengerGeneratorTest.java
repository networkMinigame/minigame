package networkgame.game.train.passenger;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import networkgame.game.train.carriage.PassengerPlace;
import networkgame.game.train.carriage.PassengerSpot;
import networkgame.game.train.carriage.PlaceArea;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.carriage.TrainPerspective;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PassengerGeneratorTest {
    private static final int SEED_COUNT = 300;

    @Test
    @DisplayName("같은 시드면 같은 배치가 나온다")
    void sameResultForSameSeed() {
        // given
        long seed = 42;

        // when
        List<Passenger> first =
                PassengerGenerator.generate(new SplittableRandom(seed), PassengerGenerator.MAX_PASSENGERS);
        List<Passenger> second =
                PassengerGenerator.generate(new SplittableRandom(seed), PassengerGenerator.MAX_PASSENGERS);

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
                .allSatisfy(count -> assertThat(count)
                        .isBetween(PassengerGenerator.MIN_PASSENGERS, PassengerGenerator.MAX_PASSENGERS));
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
    @DisplayName("여러 시드로 뽑으면 범위 안의 모든 승객 수가 나온다")
    void producesEveryPassengerCountAcrossSeeds() {
        // given
        List<SplittableRandom> randomGenerators =
                IntStream.range(0, SEED_COUNT).mapToObj(SplittableRandom::new).toList();
        Set<Integer> allowedCounts =
                integersBetween(PassengerGenerator.MIN_PASSENGERS, PassengerGenerator.MAX_PASSENGERS);

        // when
        Set<Integer> distinctCounts =
                randomGenerators.stream().map(PassengerGenerator::randomCount).collect(Collectors.toSet());

        // then
        assertThat(distinctCounts).isEqualTo(allowedCounts);
    }

    @Test
    @DisplayName("여러 시드로 만들면 승객 위치가 시드마다 다르다")
    void placesPassengersDifferentlyAcrossSeeds() {
        // given
        List<List<Passenger>> generated = generatedForManySeeds();

        // when
        long distinctPlacements = generated.stream()
                .map(passengers ->
                        passengers.stream().map(Passenger::footPosition).toList())
                .distinct()
                .count();

        // then
        assertThat(distinctPlacements).isEqualTo(SEED_COUNT);
    }

    @Test
    @DisplayName("여러 시드로 만들면 모든 승객 모습이 나온다")
    void producesEveryAppearanceAcrossSeeds() {
        // given
        List<List<Passenger>> generated = generatedForManySeeds();
        Set<Integer> allAppearances = integersBetween(0, TrainCarriage.PASSENGER_APPEARANCE_COUNT - 1);

        // when
        Set<Integer> distinctAppearances = generated.stream()
                .flatMap(List::stream)
                .map(Passenger::appearance)
                .collect(Collectors.toSet());

        // then
        assertThat(distinctAppearances).isEqualTo(allAppearances);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(names = {"FLOOR", "WINDOW", "RACK", "AIR"})
    @DisplayName("영역 자리 승객은 그 영역 안에 선다")
    void areaPassengersStandInArea(PassengerPlace place) {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> placePassengers = passengersAt(generatedPassengers, place);

        // then
        assertThat(placePassengers)
                .allSatisfy(passenger -> assertThat(areaOf(place).contains(passenger.footPosition()))
                        .isTrue());
    }

    @Test
    @DisplayName("모든 승객은 1P가 걷는 줄보다 안쪽에 선다")
    void allFeetBehindPlayerLine() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> allPassengers =
                generatedPassengers.stream().flatMap(List::stream).toList();

        // then
        assertThat(allPassengers)
                .allSatisfy(
                        passenger -> assertThat(passenger.footPosition().y()).isLessThan(TrainCarriage.START.y()));
    }

    @Test
    @DisplayName("바닥 승객의 깊이 y는 발 y와 같다")
    void floorDepthEqualsFootY() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> floorPassengers = passengersAt(generatedPassengers, PassengerPlace.FLOOR);

        // then
        assertThat(floorPassengers)
                .allSatisfy(passenger -> assertThat(passenger.depthY())
                        .isEqualTo(passenger.footPosition().y()));
    }

    @Test
    @DisplayName("좌석 승객은 그 좌석의 깊이 y와 방향을 따른다")
    void seatedPassengersFollowSeat() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<PassengerSpot> seatedSpots = passengersAt(generatedPassengers, PassengerPlace.SEAT).stream()
                .map(PassengerGeneratorTest::spotOf)
                .toList();

        // then
        assertThat(TrainCarriage.SEATS).containsAll(seatedSpots);
    }

    @Test
    @DisplayName("한 좌석에는 승객 한 마리만 앉는다")
    void seatsOnePassengerPerSeat() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Long> duplicateSeatCounts = generatedPassengers.stream()
                .map(PassengerGeneratorTest::duplicateSeatCount)
                .toList();

        // then
        assertThat(duplicateSeatCounts).containsOnly(0L);
    }

    @Test
    @DisplayName("여러 시드로 만들면 좌석 6곳이 모두 쓰인다")
    void usesEverySeatAcrossSeeds() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        Set<TrainCarriage.FootPosition> usedSeatFeet = passengersAt(generatedPassengers, PassengerPlace.SEAT).stream()
                .map(Passenger::footPosition)
                .collect(Collectors.toSet());

        // then
        assertThat(usedSeatFeet).hasSize(TrainCarriage.SEATS.size());
    }

    @Test
    @DisplayName("창가 승객은 창밖을 본다")
    void windowPassengersLookOutside() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> windowPassengers = passengersAt(generatedPassengers, PassengerPlace.WINDOW);

        // then
        assertThat(windowPassengers).extracting(Passenger::facingDirection).containsOnly(Direction.UP);
    }

    @Test
    @DisplayName("창가와 짐칸 승객의 깊이 y는 벽 아래 y다")
    void wallPassengersUseWallDepth() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> wallPassengers = generatedPassengers.stream()
                .flatMap(List::stream)
                .filter(passenger -> passenger.passengerPlace() == PassengerPlace.WINDOW
                        || passenger.passengerPlace() == PassengerPlace.RACK)
                .toList();

        // then
        assertThat(wallPassengers).extracting(Passenger::depthY).containsOnly(TrainCarriage.WALL_DEPTH_Y);
    }

    @Test
    @DisplayName("공중 승객의 깊이 y는 공중 깊이 y다")
    void airPassengersUseAirDepth() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        List<Passenger> airPassengers = passengersAt(generatedPassengers, PassengerPlace.AIR);

        // then
        assertThat(airPassengers).extracting(Passenger::depthY).containsOnly(TrainCarriage.AIR_DEPTH_Y);
    }

    @Test
    @DisplayName("여러 시드로 만들면 다섯 자리 종류가 모두 나온다")
    void producesEveryPlaceAcrossSeeds() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        Set<PassengerPlace> places = generatedPassengers.stream()
                .flatMap(List::stream)
                .map(Passenger::passengerPlace)
                .collect(Collectors.toSet());

        // then
        assertThat(places).containsExactlyInAnyOrder(PassengerPlace.values());
    }

    @Test
    @DisplayName("승객끼리 그림이 겹친 넓이는 작은 쪽 그림의 허용 비율 이하다")
    void keepsPassengersMostlyVisible() {
        // given
        List<List<Passenger>> generatedPassengers = generatedForManySeeds();

        // when
        double largestOverlapRatio = generatedPassengers.stream()
                .mapToDouble(PassengerGeneratorTest::largestOverlapRatio)
                .max()
                .orElseThrow();

        // then
        assertThat(largestOverlapRatio).isLessThanOrEqualTo(PassengerGenerator.PASSENGER_MAX_OVERLAP_RATIO);
    }

    @Test
    @DisplayName("승객 번호는 0부터 겹치지 않게 붙는다")
    void assignsSequentialIds() {
        // given
        SplittableRandom randomGenerator = new SplittableRandom(7);

        // when
        List<Passenger> passengers = PassengerGenerator.generate(randomGenerator, PassengerGenerator.MIN_PASSENGERS);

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
                .mapToObj(seed ->
                        PassengerGenerator.generate(new SplittableRandom(seed), PassengerGenerator.MAX_PASSENGERS))
                .toList();
    }

    private static Set<Integer> integersBetween(int first, int last) {
        return IntStream.rangeClosed(first, last).boxed().collect(Collectors.toSet());
    }

    private static double largestOverlapRatio(List<Passenger> passengers) {
        double largest = 0;
        for (int i = 0; i < passengers.size(); i++) {
            for (int j = i + 1; j < passengers.size(); j++) {
                Rectangle2D first = boundsOf(passengers.get(i));
                Rectangle2D second = boundsOf(passengers.get(j));
                double smallerArea = Math.min(area(first), area(second));
                double overlapRatio = overlapArea(first, second) / smallerArea;
                largest = Math.max(largest, overlapRatio);
            }
        }
        return largest;
    }

    private static double overlapArea(Rectangle2D first, Rectangle2D second) {
        double overlapWidth = Math.min(first.getMaxX(), second.getMaxX()) - Math.max(first.getX(), second.getX());
        double overlapHeight = Math.min(first.getMaxY(), second.getMaxY()) - Math.max(first.getY(), second.getY());
        return Math.max(0, overlapWidth) * Math.max(0, overlapHeight);
    }

    private static double area(Rectangle2D bounds) {
        return bounds.getWidth() * bounds.getHeight();
    }

    private static List<Passenger> passengersAt(List<List<Passenger>> generatedPassengers, PassengerPlace place) {
        return generatedPassengers.stream()
                .flatMap(List::stream)
                .filter(passenger -> passenger.passengerPlace() == place)
                .toList();
    }

    private static PlaceArea areaOf(PassengerPlace place) {
        return switch (place) {
            case FLOOR -> TrainCarriage.FLOOR_AREA;
            case WINDOW -> TrainCarriage.WINDOW_AREA;
            case RACK -> TrainCarriage.RACK_AREA;
            case AIR -> TrainCarriage.AIR_AREA;
            case SEAT -> throw new IllegalArgumentException("좌석은 영역이 아니라 정해진 6곳이다.");
        };
    }

    private static PassengerSpot spotOf(Passenger passenger) {
        return new PassengerSpot(
                passenger.passengerPlace(), passenger.footPosition(), passenger.depthY(), passenger.facingDirection());
    }

    private static long duplicateSeatCount(List<Passenger> passengers) {
        List<TrainCarriage.FootPosition> seatedFeet = passengers.stream()
                .filter(passenger -> passenger.passengerPlace() == PassengerPlace.SEAT)
                .map(Passenger::footPosition)
                .toList();
        return seatedFeet.size() - seatedFeet.stream().distinct().count();
    }

    private static Rectangle2D boundsOf(Passenger passenger) {
        return TrainPerspective.passengerBounds(passenger.footPosition(), passenger.depthY());
    }
}
