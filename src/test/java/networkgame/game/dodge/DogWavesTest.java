package networkgame.game.dodge;

import static networkgame.game.dodge.DodgeArena.GRID_SIZE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DogWavesTest {
    private static final int SEED_COUNT = 300;
    private static final int WAVE_COUNT = 20;
    private static final int DOGS_PER_WAVE = 3;
    private static final long WARNING_MILLIS = 1_000;

    private static DodgeMatch match(long seed) {
        return new DodgeMatch(
                List.of(
                        new PlayerInfo(7, "구름", 2, 0, 0, Direction.DOWN),
                        new PlayerInfo(3, "모카", 1, 0, 0, Direction.LEFT)),
                new Random(seed));
    }

    @Test
    @DisplayName("첫 웨이브는 경기 시작과 동시에 세 마리를 예고한다")
    void startsWithOneWarningWave() {
        // given
        DodgeMatch match = match(42);

        // when
        List<DogCharge> first = match.dogCharges();

        // then
        assertThat(first).hasSize(DOGS_PER_WAVE).allMatch(dog -> dog.phase() == DogCharge.Phase.WARNING);
    }

    @Test
    @DisplayName("가장 빠른 강아지도 경계에 닿을 때까지 남고 경계를 넘으면 그 강아지만 사라진다")
    void removesOnlyDogBeyondEdge() {
        // given
        DogWaves waves = firstWaveAtOppositeEdge();
        List<DogCharge> atEdge = waves.snapshot();
        List<Long> remainingIds = atEdge.stream()
                .filter(dog -> distanceFromEntry(dog) < GRID_SIZE)
                .map(DogCharge::id)
                .toList();

        // when
        waves.advance(1);

        // then
        assertThat(atEdge).hasSize(DOGS_PER_WAVE);
        assertThat(remainingIds).hasSize(DOGS_PER_WAVE - 1);
        assertThat(waves.snapshot()).extracting(DogCharge::id).containsExactlyInAnyOrderElementsOf(remainingIds);
    }

    @Test
    @DisplayName("가장 느린 강아지도 다음 웨이브 전에 반대 경계를 넘어 사라진다")
    void clearsFirstWaveBeforeNextWarning() {
        // given
        DodgeMatch match = match(42);

        // when
        match.updateGame(2_800);

        // then
        assertThat(match.dogCharges()).isEmpty();
    }

    @Test
    @DisplayName("같은 시드와 같은 갱신 순서면 같은 웨이브가 나온다")
    void reproducesWavesForSameSeed() {
        // given
        List<List<DogCharge>> expected = collectWarnings(match(42));

        // when
        List<List<DogCharge>> repeated = collectWarnings(match(42));

        // then
        assertThat(repeated).isEqualTo(expected);
    }

    @Test
    @DisplayName("여러 시드로 만들어도 한 웨이브의 세 줄은 서로 다르고 범위 안에 있다")
    void selectsDistinctLanesWithinArena() {
        // given
        int lastLane = GRID_SIZE - 1;

        // when
        List<List<DogCharge>> waves = firstWavesBySeed(SEED_COUNT);

        // then
        for (int seed = 0; seed < waves.size(); seed++) {
            assertThat(waves.get(seed))
                    .extracting(DogCharge::lane)
                    .as("seed=%d", seed)
                    .hasSize(DOGS_PER_WAVE)
                    .doesNotHaveDuplicates()
                    .allMatch(lane -> lane >= 0 && lane <= lastLane);
        }
    }

    @Test
    @DisplayName("여러 시드로 만들어도 한 웨이브의 강아지는 같은 방향으로 달린다")
    void sharesDirectionWithinEachWave() {
        // given
        List<Direction> directions = List.of(Direction.RIGHT, Direction.LEFT, Direction.DOWN);

        // when
        List<List<DogCharge>> waves = firstWavesBySeed(SEED_COUNT);

        // then
        for (int seed = 0; seed < waves.size(); seed++) {
            List<DogCharge> wave = waves.get(seed);

            assertThat(wave.getFirst().direction()).isIn(directions);
            assertThat(wave)
                    .hasSize(DOGS_PER_WAVE)
                    .extracting(DogCharge::direction)
                    .as("seed=%d", seed)
                    .containsOnly(wave.getFirst().direction());
        }
    }

    @Test
    @DisplayName("여러 시드로 만들면 모든 줄과 세 방향이 한 번 이상 나온다")
    void coversAllLanesAndSupportedDirections() {
        // given
        List<Integer> lanes = IntStream.range(0, GRID_SIZE).boxed().toList();

        // when
        List<DogCharge> dogs =
                firstWavesBySeed(SEED_COUNT).stream().flatMap(List::stream).toList();

        // then
        assertThat(dogs).extracting(DogCharge::lane).containsAll(lanes);
        assertThat(dogs).extracting(DogCharge::direction).containsOnly(Direction.RIGHT, Direction.LEFT, Direction.DOWN);
    }

    private static List<List<DogCharge>> firstWavesBySeed(int seedCount) {
        return IntStream.range(0, seedCount)
                .mapToObj(seed -> new DogWaves(new Random(seed)).snapshot())
                .toList();
    }

    @Test
    @DisplayName("속도는 시드에 따라 달라지고 같은 시드에서는 같은 순서로 배정된다")
    void randomizesSpeedsReproducibly() {
        // given
        List<List<Double>> samples = IntStream.range(0, SEED_COUNT)
                .mapToObj(DogWavesTest::firstWaveSpeeds)
                .toList();

        // when
        List<Double> repeated = firstWaveSpeeds(42);

        // then
        assertThat(repeated).isEqualTo(samples.get(42));
        assertThat(samples.stream().distinct().count()).isGreaterThan(1);
        assertThat(samples)
                .allSatisfy(speeds -> assertThat(speeds)
                        .hasSize(DOGS_PER_WAVE)
                        .doesNotHaveDuplicates()
                        .isSubsetOf(3.0, 3.5, 4.0, 4.5, 5.0));
        assertThat(samples).flatExtracting(speeds -> speeds).containsOnly(3.0, 3.5, 4.0, 4.5, 5.0);
    }

    private static List<Double> firstWaveSpeeds(long seed) {
        DodgeMatch match = match(seed);
        match.updateGame(WARNING_MILLIS + 1_000);
        return match.dogCharges().stream().map(DogWavesTest::distanceFromEntry).toList();
    }

    private static double distanceFromEntry(DogCharge dog) {
        return switch (dog.direction()) {
            case RIGHT -> dog.position().x();
            case LEFT -> GRID_SIZE - dog.position().x();
            case DOWN -> dog.position().y();
            case UP -> throw new AssertionError("지원하지 않는 방향");
        };
    }

    @Test
    @DisplayName("웨이브마다 세 마리가 동시에 출발하고 각자 배정된 속도를 유지한다")
    void keepsIndividualSpeedsAcrossTicks() {
        // given
        DodgeMatch match = match(42);
        List<List<Double>> assignments = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            match.updateGame(WARNING_MILLIS);
            List<DogCharge> start = match.dogCharges();

            // when
            match.updateGame(500);
            List<DogCharge> halfway = match.dogCharges();
            match.updateGame(500);
            List<DogCharge> afterOneSecond = match.dogCharges();

            // then
            assertThat(start)
                    .hasSize(DOGS_PER_WAVE)
                    .allMatch(dog -> dog.phase() == DogCharge.Phase.CHARGING && distanceFromEntry(dog) == 0);
            List<Double> speeds =
                    afterOneSecond.stream().map(DogWavesTest::distanceFromEntry).toList();
            assertThat(speeds).hasSize(DOGS_PER_WAVE).doesNotHaveDuplicates();
            assertThat(halfway).extracting(dog -> 2 * distanceFromEntry(dog)).containsExactlyElementsOf(speeds);
            assignments.add(speeds);
            match.updateGame(1_000);
        }
        assertThat(assignments.stream().distinct().count()).isGreaterThan(1);
    }

    private static DogWaves firstWaveAtOppositeEdge() {
        for (int seed = 0; seed < SEED_COUNT; seed++) {
            DogWaves waves = new DogWaves(new Random(seed));
            waves.advance(WARNING_MILLIS + 1_000);
            if (waves.snapshot().stream().anyMatch(dog -> distanceFromEntry(dog) == GRID_SIZE)) {
                return waves;
            }
        }
        throw new AssertionError("돌진 1초 후 반대편 경계에 도달한 강아지가 없습니다.");
    }

    @Test
    @DisplayName("웨이브가 이어져도 강아지 ID는 겹치지 않는다")
    void assignsUniqueIdsAcrossWaves() {
        // given
        DodgeMatch match = match(42);

        // when
        List<List<DogCharge>> waves = collectWarnings(match);

        // then
        assertThat(waves)
                .flatExtracting(wave -> wave)
                .hasSize(WAVE_COUNT * DOGS_PER_WAVE)
                .extracting(DogCharge::id)
                .doesNotHaveDuplicates();
    }

    private static List<List<DogCharge>> collectWarnings(DodgeMatch match) {
        List<List<DogCharge>> waves = new ArrayList<>();
        for (int i = 0; i < WAVE_COUNT; i++) {
            waves.add(match.dogCharges().stream()
                    .filter(dog -> dog.phase() == DogCharge.Phase.WARNING)
                    .toList());
            match.updateGame(3_000);
        }
        return waves;
    }

    @ParameterizedTest
    @CsvSource({"0,3000", "10000,2500", "20000,2000", "30000,1500", "40000,1000", "55000,1000"})
    @DisplayName("웨이브 시작 시각에 따라 다음 예고까지의 간격이 줄고 최소 1초를 유지한다")
    void reducesSpawnInterval(long waveStartMillis, long intervalMillis) {
        // given
        DodgeMatch match = match(7);
        match.updateGame(waveStartMillis);
        List<Long> currentIds = match.dogCharges().stream().map(DogCharge::id).toList();

        // when
        match.updateGame(intervalMillis - 1);
        List<DogCharge> before = match.dogCharges();
        match.updateGame(1);
        List<DogCharge> after = match.dogCharges();

        // then
        assertThat(before).allMatch(dog -> currentIds.contains(dog.id()));
        assertThat(after)
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.WARNING)
                .hasSize(DOGS_PER_WAVE)
                .extracting(DogCharge::id)
                .doesNotContainAnyElementsOf(currentIds);
    }

    @Test
    @DisplayName("생성 시점 여러 개를 한 번에 지나도 새 웨이브는 한 번만 예고한다")
    void warnsOnceAfterDelayedTick() {
        // given
        DodgeMatch match = match(13);

        // when
        match.updateGame(40_000);

        // then
        assertThat(match.dogCharges()).hasSize(DOGS_PER_WAVE).allMatch(dog -> dog.phase() == DogCharge.Phase.WARNING);
    }

    @Test
    @DisplayName("세 웨이브가 겹치면 앞 두 웨이브는 돌진하고 마지막 웨이브는 예고한다")
    void warnsWhileEarlierWavesAreCharging() {
        // given
        DodgeMatch match = match(13);
        match.updateGame(40_000);
        match.updateGame(1_000);
        List<Long> earlierIds = match.dogCharges().stream().map(DogCharge::id).toList();

        // when
        match.updateGame(1_000);

        // then
        List<DogCharge> overlapping = match.dogCharges();
        assertThat(overlapping)
                .hasSize(3 * DOGS_PER_WAVE)
                .extracting(DogCharge::id)
                .doesNotHaveDuplicates();
        assertThat(overlapping)
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.CHARGING)
                .hasSize(2 * DOGS_PER_WAVE)
                .extracting(DogCharge::id)
                .containsExactlyInAnyOrderElementsOf(earlierIds);
        assertThat(overlapping)
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.WARNING)
                .hasSize(DOGS_PER_WAVE)
                .extracting(DogCharge::id)
                .doesNotContainAnyElementsOf(earlierIds);
    }

    @Test
    @DisplayName("겹친 웨이브에서 가장 오래된 세 마리가 모두 나가도 다음 웨이브는 유지된다")
    void keepsLaterWavesAfterOldestWaveLeaves() {
        // given
        DodgeMatch match = match(13);
        match.updateGame(40_000);
        match.updateGame(1_000);
        List<Long> laterIds = match.dogCharges().stream()
                .filter(dog -> dog.phase() == DogCharge.Phase.WARNING)
                .map(DogCharge::id)
                .toList();
        match.updateGame(1_000);

        // when
        match.updateGame(800);

        // then
        assertThat(match.dogCharges())
                .hasSize(2 * DOGS_PER_WAVE)
                .extracting(DogCharge::id)
                .containsAll(laterIds);
    }

    @Test
    @DisplayName("새 경기는 이전 경기가 진행한 돌진을 이어받지 않는다")
    void startsNewMatchWithoutPreviousCharges() {
        // given
        DodgeMatch first = match(11);
        List<DogCharge> initial = first.dogCharges();
        first.updateGame(1_500);

        // when
        DodgeMatch next = match(11);

        // then
        assertThat(next.dogCharges()).isEqualTo(initial);
    }

    @Test
    @DisplayName("조회한 돌진 목록은 변경할 수 없다")
    void rejectsChangesToChargeSnapshot() {
        // given
        List<DogCharge> charges = match(11).dogCharges();

        // when
        Throwable thrown = catchThrowable(charges::clear);

        // then
        assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
    }
}
