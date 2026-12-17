package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DogWavesTest {
    private static DodgeMatch match(long seed) {
        return new DodgeMatch(
                List.of(
                        new PlayerInfo(7, "구름", 2, 0, 0, Direction.DOWN),
                        new PlayerInfo(3, "모카", 1, 0, 0, Direction.LEFT)),
                new Random(seed));
    }

    @ParameterizedTest
    @CsvSource({"0, RIGHT", "2, LEFT", "3, DOWN"})
    @DisplayName("1초 예고 뒤 출발하여 예고한 줄의 중심을 따라 달리고 반대편 경계를 넘으면 사라진다")
    void chargesAlongAnnouncedLane(long seed, Direction direction) {
        // given
        DodgeMatch match = match(seed);
        DogCharge warning = match.dogCharges().getFirst();
        double center = warning.lane() + 0.5;
        DodgeArena.Position entry = switch (direction) {
            case RIGHT -> new DodgeArena.Position(0, center);
            case LEFT -> new DodgeArena.Position(5, center);
            case DOWN -> new DodgeArena.Position(center, 0);
            case UP -> throw new AssertionError(direction);
        };

        // when
        match.updateGame(999);
        DogCharge before = match.dogCharges().getFirst();
        match.updateGame(1);
        DogCharge start = match.dogCharges().getFirst();
        match.updateGame(250);
        DogCharge moving = match.dogCharges().getFirst();
        match.updateGame(1_000);
        DogCharge exit = match.dogCharges().getFirst();
        match.updateGame(1);

        // then
        assertThat(warning.direction()).isEqualTo(direction);
        assertThat(warning.phase()).isEqualTo(DogCharge.Phase.WARNING);
        assertThat(before).isEqualTo(warning);
        assertThat(start)
                .isEqualTo(new DogCharge(warning.id(), direction, warning.lane(), DogCharge.Phase.CHARGING, entry));
        assertThat(moving.position())
                .isEqualTo(new DodgeArena.Position(entry.x() + direction.dx(), entry.y() + direction.dy()));
        assertThat(exit.position())
                .isEqualTo(new DodgeArena.Position(entry.x() + 5 * direction.dx(), entry.y() + 5 * direction.dy()));
        assertThat(match.dogCharges()).isEmpty();
    }

    @Test
    @DisplayName("같은 난수와 갱신 순서에서 웨이브가 재현되고 같은 줄이나 강아지 ID가 중복되지 않는다")
    void reproducesDistinctLanesAndIds() {
        // given
        DodgeMatch first = match(42);
        DodgeMatch second = match(42);

        // when
        List<List<DogCharge>> waves = collectWarnings(first);
        List<List<DogCharge>> repeated = collectWarnings(second);

        // then
        assertThat(waves).isEqualTo(repeated);
        assertThat(waves).hasSize(20).allSatisfy(wave -> {
            assertThat(wave).hasSize(2);
            assertThat(wave)
                    .extracting(DogCharge::lane)
                    .doesNotHaveDuplicates()
                    .allSatisfy(lane -> assertThat(lane).isBetween(0, DodgeArena.GRID_SIZE - 1));
            assertThat(wave)
                    .extracting(DogCharge::direction)
                    .containsOnly(wave.getFirst().direction());
        });
        assertThat(waves).flatExtracting(wave -> wave).extracting(DogCharge::id).doesNotHaveDuplicates();
    }

    private static List<List<DogCharge>> collectWarnings(DodgeMatch match) {
        List<List<DogCharge>> waves = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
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
    @DisplayName("긴 갱신 뒤에는 새 예고 하나만 시작하고 겹친 웨이브는 각자 경계를 넘을 때 제거된다")
    void handlesDelayedTickAndOverlappingWaves() {
        // given
        DodgeMatch match = match(13);

        // when
        match.updateGame(40_000);
        List<DogCharge> delayed = match.dogCharges();
        match.updateGame(1_000);
        match.updateGame(1_000);
        List<DogCharge> overlapping = match.dogCharges();
        match.updateGame(251);
        List<DogCharge> remaining = match.dogCharges();

        // then
        assertThat(delayed).hasSize(2).allMatch(dog -> dog.phase() == DogCharge.Phase.WARNING);
        assertThat(overlapping).hasSize(6).extracting(DogCharge::id).doesNotHaveDuplicates();
        assertThat(overlapping)
                .filteredOn(dog -> dog.phase() == DogCharge.Phase.CHARGING)
                .hasSize(4);
        assertThat(remaining)
                .hasSize(4)
                .extracting(DogCharge::id)
                .doesNotContainAnyElementsOf(delayed.stream().map(DogCharge::id).toList());
    }

    @Test
    @DisplayName("조회한 목록은 변경할 수 없고 새 경기는 이전 경기의 돌진을 이어받지 않는다")
    void isolatesMatchesAndSnapshots() {
        // given
        DodgeMatch first = match(11);
        List<DogCharge> initial = first.dogCharges();

        // when
        first.updateGame(1_500);
        DodgeMatch next = match(11);

        // then
        assertThat(first.dogCharges()).isNotEqualTo(initial);
        assertThat(next.dogCharges()).isEqualTo(initial);
        assertThatThrownBy(initial::clear).isInstanceOf(UnsupportedOperationException.class);
    }
}
