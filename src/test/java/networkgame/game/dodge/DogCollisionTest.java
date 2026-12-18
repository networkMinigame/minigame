package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;

import networkgame.game.dodge.DodgeArena.Position;
import networkgame.game.dodge.DogWaves.Dog;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class DogCollisionTest {
    private static final Dog RIGHT = new Dog(0, Direction.RIGHT, 2, 0, 5);

    @ParameterizedTest
    @CsvSource({"999,false", "1000,true", "1001,true"})
    @DisplayName("출발선에 있어도 예고가 끝나는 순간부터만 충돌한다")
    void checksLaunchBoundary(double endMillis, boolean expected) {
        // given
        Position player = new Position(0.3, 2.5);

        // when
        boolean collided = DogCollision.collidesWithPlayer(RIGHT, new PlayerStep(player, player, 0, endMillis));

        // then
        assertThat(collided).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"3.09999,true", "3.1,true", "3.10001,false"})
    @DisplayName("중심 거리가 두 반지름의 합과 같으면 접촉이다")
    void includesTangency(double y, boolean expected) {
        // given
        Position player = new Position(2.5, y);

        // when
        boolean collided = DogCollision.collidesWithPlayer(RIGHT, new PlayerStep(player, player, 1000, 2000));

        // then
        assertThat(collided).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(
            value = Direction.class,
            names = {"DOWN", "LEFT", "RIGHT"})
    @DisplayName("예고부터 퇴장까지 한 번에 갱신해도 중앙을 지나친 충돌을 찾는다")
    void catchesPassThrough(Direction direction) {
        // given
        Dog dog = new Dog(1, direction, 2, 0, 4.5);
        Position center = new Position(2.5, 2.5);

        // when
        boolean collided = DogCollision.collidesWithPlayer(dog, new PlayerStep(center, center, 0, 3000));

        // then
        assertThat(collided).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"1.5,true", "2.4,false"})
    @DisplayName("경로가 교차해도 같은 시각에 가까워질 때만 충돌한다")
    void comparesSimultaneousPositions(double y, boolean expected) {
        // given
        Position start = new Position(2.5, y);
        Position end = new Position(2.5, y + 2);

        // when
        boolean collided = DogCollision.collidesWithPlayer(RIGHT, new PlayerStep(start, end, 1000, 2000));

        // then
        assertThat(collided).isEqualTo(expected);
    }

    @Test
    @DisplayName("예고 중에만 출발선에 가까웠다면 충돌하지 않는다")
    void excludesMovementBeforeLaunch() {
        // given
        Position start = new Position(0.3, 2.5);
        Position end = new Position(2.5, 2.5);

        // when
        boolean collided = DogCollision.collidesWithPlayer(RIGHT, new PlayerStep(start, end, 0, 1100));

        // then
        assertThat(collided).isFalse();
    }

    @Test
    @DisplayName("갱신을 시작할 때 겹쳤다면 이후 멀어져도 충돌이다")
    void includesInitialOverlap() {
        // given
        Position player = new Position(2.5, 2.5);

        // when
        boolean collided = DogCollision.collidesWithPlayer(RIGHT, new PlayerStep(player, player, 1500, 1900));

        // then
        assertThat(collided).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"2000,true", "2001,false"})
    @DisplayName("반대편 경계에 닿은 순간까지 검사하고 퇴장한 뒤에는 무시한다")
    void checksExitBoundary(double time, boolean expected) {
        // given
        Position player = new Position(4.7, 2.5);

        // when
        boolean collided = DogCollision.collidesWithPlayer(RIGHT, new PlayerStep(player, player, time, time));

        // then
        assertThat(collided).isEqualTo(expected);
    }
}
