package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.data.Offset.offset;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import networkgame.game.MiniGame;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DodgeMovementTest {
    private DodgeMatch dodgeMatch;

    @BeforeEach
    void createMatch() {
        dodgeMatch = new DodgeMatch(List.of(
                new PlayerInfo(7, "첫째", 2, 0, 0, Direction.DOWN), new PlayerInfo(3, "둘째", 1, 0, 0, Direction.DOWN)));
    }

    @ParameterizedTest
    @CsvSource({"RIGHT,2.5,1.5", "LEFT,0.5,1.5", "DOWN,1.5,2.5", "UP,1.5,0.5"})
    @DisplayName("공통 게임 인터페이스로 입력과 갱신을 호출하면 누른 방향으로 이동한다")
    void movesThroughMiniGameInterface(Direction direction, double x, double y) {
        // given
        MiniGame game = dodgeMatch;
        game.setPressedDirections(7, Set.of(direction));

        // when
        game.updateGame(500);

        // then
        assertThat(positionOf(7)).isEqualTo(new DodgeArena.Position(x, y));
    }

    @ParameterizedTest
    @CsvSource({"UP,LEFT", "UP,RIGHT", "DOWN,LEFT", "DOWN,RIGHT"})
    @DisplayName("대각선 이동 거리도 직선과 같은 속도다")
    void normalizesDiagonalSpeed(Direction vertical, Direction horizontal) {
        // given
        DodgeArena.Position start = positionOf(7);
        dodgeMatch.setPressedDirections(7, Set.of(vertical, horizontal));

        // when
        dodgeMatch.updateGame(500);

        // then
        DodgeArena.Position end = positionOf(7);
        assertThat(Math.hypot(end.x() - start.x(), end.y() - start.y())).isCloseTo(1.0, offset(0.000001));
        assertThat(Math.signum(end.x() - start.x())).isEqualTo(horizontal.dx());
        assertThat(Math.signum(end.y() - start.y())).isEqualTo(vertical.dy());
    }

    @ParameterizedTest
    @CsvSource({"RIGHT,4.7,1.5", "LEFT,0.3,1.5", "DOWN,1.5,4.7", "UP,1.5,0.3"})
    @DisplayName("긴 갱신 간격에도 고양이 반지름을 고려한 모든 경계를 넘지 않는다")
    void clampsAllArenaBoundaries(Direction direction, double x, double y) {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(direction));

        // when
        dodgeMatch.updateGame(10_000);

        // then
        assertThat(positionOf(7)).isEqualTo(new DodgeArena.Position(x, y));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("참가자가 여러 명이어도 입력한 playerId만 움직인다")
    void movesOnlyRequestedPlayer(int playerCount) {
        // given
        List<PlayerInfo> players = new ArrayList<>();
        for (int index = 0; index < playerCount; index++) {
            players.add(new PlayerInfo(10 + index, "참가자" + index, index, 0, 0, Direction.DOWN));
        }
        DodgeMatch populated = new DodgeMatch(players);
        List<DodgeMatch.Participant> before = populated.participants();
        int targetIndex = playerCount - 1;
        populated.setPressedDirections(10 + targetIndex, Set.of(Direction.UP));

        // when
        populated.updateGame(100);

        // then
        for (int index = 0; index < playerCount; index++) {
            DodgeMatch.Participant after = populated.participants().get(index);
            if (index == targetIndex) {
                assertThat(after.position().y())
                        .isLessThan(before.get(index).position().y());
            } else {
                assertThat(after).isEqualTo(before.get(index));
            }
        }
    }

    @Test
    @DisplayName("키를 모두 놓으면 이전 입력이 남지 않고 멈춘다")
    void stopsWhenKeysReleased() {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));
        dodgeMatch.updateGame(100);
        DodgeArena.Position before = positionOf(7);

        // when
        dodgeMatch.setPressedDirections(7, Set.of());
        dodgeMatch.updateGame(500);

        // then
        assertThat(positionOf(7)).isEqualTo(before);
    }

    @Test
    @DisplayName("입력을 받지 않은 참가자는 움직이지 않는다")
    void staysStillWithoutInput() {
        // given
        List<DodgeMatch.Participant> before = dodgeMatch.participants();

        // when
        dodgeMatch.updateGame(500);

        // then
        assertThat(dodgeMatch.participants()).isEqualTo(before);
    }

    @Test
    @DisplayName("서로 반대인 방향 입력은 상쇄된다")
    void cancelsOppositeDirections() {
        // given
        DodgeArena.Position before = positionOf(7);
        dodgeMatch.setPressedDirections(7, EnumSet.allOf(Direction.class));

        // when
        dodgeMatch.updateGame(500);

        // then
        assertThat(positionOf(7)).isEqualTo(before);
    }

    @Test
    @DisplayName("같은 총 경과 시간이면 갱신을 나눠도 이동 거리가 같다")
    void movementDoesNotDependOnTickCount() {
        // given
        DodgeMatch split = new DodgeMatch(List.of(
                new PlayerInfo(7, "첫째", 2, 0, 0, Direction.DOWN), new PlayerInfo(3, "둘째", 1, 0, 0, Direction.DOWN)));
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));
        split.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        dodgeMatch.updateGame(500);
        for (int tick = 0; tick < 5; tick++) split.updateGame(100);

        // then
        assertThat(split.participants().getFirst().position().x())
                .isCloseTo(positionOf(7).x(), offset(0.000001));
    }

    @Test
    @DisplayName("원본 키 집합을 바꿔도 이미 전달한 입력은 유지된다")
    void snapshotsDirections() {
        // given
        Set<Direction> directions = EnumSet.of(Direction.RIGHT);
        dodgeMatch.setPressedDirections(7, directions);
        directions.clear();

        // when
        dodgeMatch.updateGame(500);

        // then
        assertThat(positionOf(7)).isEqualTo(new DodgeArena.Position(2.5, 1.5));
    }

    @Test
    @DisplayName("참가하지 않은 playerId의 입력은 무시한다")
    void ignoresUnknownPlayerInput() {
        // given
        List<DodgeMatch.Participant> before = dodgeMatch.participants();

        // when
        dodgeMatch.setPressedDirections(99, Set.of(Direction.RIGHT));
        dodgeMatch.updateGame(500);

        // then
        assertThat(dodgeMatch.participants()).isEqualTo(before);
    }

    @Test
    @DisplayName("이동 후에도 닉네임 색상 ID 매핑을 유지한다")
    void preservesPlayerIdentity() {
        // given
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        dodgeMatch.updateGame(500);

        // then
        DodgeMatch.Participant player = dodgeMatch.participants().getFirst();
        assertThat(player.playerId()).isEqualTo(7);
        assertThat(player.name()).isEqualTo("첫째");
        assertThat(player.character()).isEqualTo(2);
    }

    @Test
    @DisplayName("음수 경과 시간은 예외로 거부한다")
    void rejectsNegativeElapsedTime() {
        // when
        Throwable failure = catchThrowable(() -> dodgeMatch.updateGame(-1));

        // then
        assertThat(failure).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("경과 시간이 0이면 위치를 바꾸지 않는다")
    void doesNotMoveWithoutElapsedTime() {
        // given
        List<DodgeMatch.Participant> before = dodgeMatch.participants();
        dodgeMatch.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        dodgeMatch.updateGame(0);

        // then
        assertThat(dodgeMatch.participants()).isEqualTo(before);
    }

    private DodgeArena.Position positionOf(int playerId) {
        return dodgeMatch.participants().stream()
                .filter(player -> player.playerId() == playerId)
                .findFirst()
                .orElseThrow()
                .position();
    }
}
