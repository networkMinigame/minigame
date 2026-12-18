package networkgame.game.dodge;

import static networkgame.game.dodge.DodgeArena.GRID_SIZE;
import static org.assertj.core.api.Assertions.assertThat;

import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DogTest {
    private static final int LANE = 1;
    private static final long WARNING_START_MILLIS = 3_000;

    @ParameterizedTest
    @EnumSource(
            value = Direction.class,
            names = {"RIGHT", "LEFT", "DOWN"})
    @DisplayName("예고 1초 동안은 출발선에서 예고 상태로 머문다")
    void waitsAtEntryDuringWarning(Direction direction) {
        // given
        DogWaves.Dog dog = new DogWaves.Dog(1, direction, LANE, WARNING_START_MILLIS, 4.0);

        // when
        DogCharge warning = dog.stateAt(WARNING_START_MILLIS + 999);

        // then
        assertThat(warning).isEqualTo(new DogCharge(1, direction, LANE, DogCharge.Phase.WARNING, entryOf(direction)));
    }

    @ParameterizedTest
    @EnumSource(
            value = Direction.class,
            names = {"RIGHT", "LEFT", "DOWN"})
    @DisplayName("예고가 끝나면 출발선에서 돌진을 시작한다")
    void startsChargingAtEntryAfterWarning(Direction direction) {
        // given
        DogWaves.Dog dog = new DogWaves.Dog(1, direction, LANE, WARNING_START_MILLIS, 4.0);

        // when
        DogCharge start = dog.stateAt(WARNING_START_MILLIS + 1_000);

        // then
        assertThat(start).isEqualTo(new DogCharge(1, direction, LANE, DogCharge.Phase.CHARGING, entryOf(direction)));
    }

    @ParameterizedTest
    @EnumSource(
            value = Direction.class,
            names = {"RIGHT", "LEFT", "DOWN"})
    @DisplayName("돌진 중에는 줄의 중심을 따라 초당 4칸씩 이동한다")
    void chargesAlongLaneCenterAtFourCellsPerSecond(Direction direction) {
        // given
        DogWaves.Dog dog = new DogWaves.Dog(1, direction, LANE, WARNING_START_MILLIS, 4.0);
        DodgeArena.Position entry = entryOf(direction);

        // when
        DogCharge moving = dog.stateAt(WARNING_START_MILLIS + 1_250);

        // then
        assertThat(moving.position())
                .isEqualTo(new DodgeArena.Position(entry.x() + direction.dx(), entry.y() + direction.dy()));
    }

    private static DodgeArena.Position entryOf(Direction direction) {
        double center = LANE + 0.5;
        return switch (direction) {
            case RIGHT -> new DodgeArena.Position(0, center);
            case LEFT -> new DodgeArena.Position(GRID_SIZE, center);
            case DOWN -> new DodgeArena.Position(center, 0);
            case UP -> throw new AssertionError(direction);
        };
    }
}
