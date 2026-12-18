package networkgame.game.dodge;

import static networkgame.game.dodge.DodgeArena.GRID_SIZE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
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
    private static final long MILLIS_PER_CELL = 250;
    private static final long ARRIVAL_MILLIS = 1_000 + GRID_SIZE * MILLIS_PER_CELL;

    private static DodgeMatch match(long seed) {
        return new DodgeMatch(
                List.of(
                        new PlayerInfo(7, "구름", 2, 0, 0, Direction.DOWN),
                        new PlayerInfo(3, "모카", 1, 0, 0, Direction.LEFT)),
                new Random(seed));
    }

    @Test
    @DisplayName("첫 웨이브는 경기 시작과 동시에 두 마리를 예고한다")
    void startsWithOneWarningWave() {
        // given
        DodgeMatch match = match(42);

        // when
        List<DogCharge> first = match.dogCharges();

        // then
        assertThat(first).hasSize(2).allMatch(dog -> dog.phase() == DogCharge.Phase.WARNING);
    }

    @Test
    @DisplayName("반대편 경계에 닿은 강아지는 아직 목록에 남아 있다")
    void keepsDogsAtOppositeEdge() {
        // given
        DodgeMatch match = match(42);
        List<DogCharge> initial = match.dogCharges();

        // when
        match.updateGame(ARRIVAL_MILLIS);

        // then
        List<DogCharge> atEdge = match.dogCharges();
        assertThat(atEdge).hasSize(2);
        for (DogCharge dog : initial) {
            Direction direction = dog.direction();
            DodgeArena.Position exit = new DodgeArena.Position(
                    dog.position().x() + GRID_SIZE * direction.dx(),
                    dog.position().y() + GRID_SIZE * direction.dy());
            assertThat(atEdge).contains(new DogCharge(dog.id(), direction, dog.lane(), DogCharge.Phase.CHARGING, exit));
        }
    }

    @Test
    @DisplayName("반대편 경계를 넘은 강아지는 목록에서 제거한다")
    void removesDogsBeyondOppositeEdge() {
        // given
        DodgeMatch match = match(42);

        // when
        match.updateGame(ARRIVAL_MILLIS + 1);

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
    @DisplayName("여러 시드로 만들어도 한 웨이브의 두 줄은 서로 다르고 범위 안에 있다")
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
                    .hasSize(2)
                    .doesNotHaveDuplicates()
                    .allMatch(lane -> lane >= 0 && lane <= lastLane);
        }
    }

    @Test
    @DisplayName("여러 시드로 만들어도 한 웨이브의 강아지는 같은 방향으로 달린다")
    void sharesDirectionWithinEachWave() {
        // given
        int dogsPerWave = 2;

        // when
        List<List<DogCharge>> waves = firstWavesBySeed(SEED_COUNT);

        // then
        for (int seed = 0; seed < waves.size(); seed++) {
            List<DogCharge> wave = waves.get(seed);

            assertThat(wave)
                    .hasSize(dogsPerWave)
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

    @ParameterizedTest
    @CsvSource({"0, 0, 1", "4, 3, 3", "2, 2, 3", "2, 1, 1"})
    @DisplayName("두 번째 줄은 첫 줄을 건너뛰고 범위 안에서 고른다")
    void picksSecondLaneSkippingFirst(int first, int drawnSecond, int expectedSecond) {
        // given
        RandomGenerator random = fixedInts(0, first, drawnSecond);

        // when
        List<DogCharge> wave = new DogWaves(random).snapshot();

        // then
        assertThat(wave).extracting(DogCharge::lane).containsExactly(first, expectedSecond);
    }

    private static RandomGenerator fixedInts(int... values) {
        return new RandomGenerator() {
            private int index;

            @Override
            public long nextLong() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int nextInt(int bound) {
                int value = values[index++];
                assertThat(value).isBetween(0, bound - 1);
                return value;
            }
        };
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
                .hasSize(WAVE_COUNT * 2)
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
                .hasSize(2)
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
        assertThat(match.dogCharges()).hasSize(2).allMatch(dog -> dog.phase() == DogCharge.Phase.WARNING);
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
        assertThat(overlapping).hasSize(6).extracting(DogCharge::id).doesNotHaveDuplicates();
        assertThat(overlapping)
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.CHARGING)
                .hasSize(4)
                .extracting(DogCharge::id)
                .containsExactlyInAnyOrderElementsOf(earlierIds);
        assertThat(overlapping)
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.WARNING)
                .hasSize(2)
                .extracting(DogCharge::id)
                .doesNotContainAnyElementsOf(earlierIds);
    }

    @Test
    @DisplayName("겹친 웨이브는 먼저 출발한 웨이브부터 경계를 넘을 때 제거한다")
    void removesOnlyOldestWaveAfterItLeavesArena() {
        // given
        DodgeMatch match = match(13);
        // 40초부터 1초 간격으로 세 웨이브가 생긴다. 42초에는 앞 두 웨이브가 돌진 중이다.
        match.updateGame(40_000);
        List<Long> oldestIds = match.dogCharges().stream().map(DogCharge::id).toList();
        match.updateGame(1_000);
        match.updateGame(1_000);
        match.updateGame(ARRIVAL_MILLIS - 2_000); // 가장 먼저 출발한 두 마리가 반대편 경계에 도달한다.
        List<Long> idsAtEdge = match.dogCharges().stream().map(DogCharge::id).toList();
        List<Long> laterIds =
                idsAtEdge.stream().filter(id -> !oldestIds.contains(id)).toList();

        // when
        match.updateGame(1);

        // then
        assertThat(idsAtEdge).containsAll(oldestIds);
        assertThat(match.dogCharges())
                .hasSize(4)
                .extracting(DogCharge::id)
                .containsExactlyInAnyOrderElementsOf(laterIds);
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
