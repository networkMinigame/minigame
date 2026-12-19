package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.rules.TrainRules;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TrainMovementTest {
    private static final double START_X = TrainCarriage.START.x();
    private static final double START_Y = TrainCarriage.START.y();
    private static final double PIXELS_PER_SECOND = TrainRules.PLAYER_PIXELS_PER_SECOND;

    private TrainMatch trainMatch;
    private List<TrainMatch.Participant> startingParticipants;

    @BeforeEach
    void createMatch() {
        trainMatch = new TrainMatch(
                List.of(
                        new PlayerInfo(7, "첫째", 0, 0, 0, Direction.DOWN),
                        new PlayerInfo(3, "둘째", 1, 0, 0, Direction.DOWN)),
                new SplittableRandom(1));
        startingParticipants = trainMatch.participants();
    }

    @Test
    @DisplayName("오른쪽을 누르면 경과 시간만큼 오른쪽으로 걷는다")
    void movesRight() {
        // given
        trainMatch.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(footOf(7)).isEqualTo(new TrainCarriage.FootPosition(START_X + PIXELS_PER_SECOND, START_Y));
    }

    @Test
    @DisplayName("왼쪽을 누르면 경과 시간만큼 왼쪽으로 걷는다")
    void movesLeft() {
        // given
        walkRightFor(2_000);
        trainMatch.setPressedDirections(7, Set.of(Direction.LEFT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(footOf(7)).isEqualTo(new TrainCarriage.FootPosition(START_X + PIXELS_PER_SECOND, START_Y));
    }

    @Test
    @DisplayName("왼쪽으로 걸으면 왼쪽을 본다")
    void facesLeftWhenWalkingLeft() {
        // given
        walkRightFor(2_000);
        trainMatch.setPressedDirections(7, Set.of(Direction.LEFT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(participant(7).facingDirection()).isEqualTo(Direction.LEFT);
    }

    @Test
    @DisplayName("왼쪽과 오른쪽을 같이 누르면 멈춘다")
    void stopsWhenBothHorizontalPressed() {
        // given
        trainMatch.setPressedDirections(7, Set.of(Direction.LEFT, Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(participant(7)).isEqualTo(startingParticipant(7));
    }

    @ParameterizedTest
    @EnumSource(
            value = Direction.class,
            names = {"UP", "DOWN"})
    @DisplayName("위나 아래만 누르면 위치와 방향이 그대로다")
    void ignoresVerticalInput(Direction vertical) {
        // given
        trainMatch.setPressedDirections(7, Set.of(vertical));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(participant(7)).isEqualTo(startingParticipant(7));
    }

    @Test
    @DisplayName("위와 오른쪽을 같이 누르면 오른쪽으로만 걷는다")
    void movesOnlyHorizontallyWithDiagonalInput() {
        // given
        trainMatch.setPressedDirections(7, Set.of(Direction.UP, Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(footOf(7)).isEqualTo(new TrainCarriage.FootPosition(START_X + PIXELS_PER_SECOND, START_Y));
    }

    @Test
    @DisplayName("입구보다 왼쪽으로는 가지 않는다")
    void stopsAtLeftEnd() {
        // given
        trainMatch.setPressedDirections(7, Set.of(Direction.LEFT));

        // when
        trainMatch.updateGame(60_000);

        // then
        assertThat(participant(7).footPosition().x()).isEqualTo(TrainCarriage.PLAYER_MIN_X);
    }

    @Test
    @DisplayName("객차 오른쪽 끝을 넘어가지 않는다")
    void stopsAtRightEnd() {
        // given
        trainMatch.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        trainMatch.updateGame(60_000);

        // then
        assertThat(participant(7).footPosition().x()).isEqualTo(TrainCarriage.PLAYER_MAX_X);
    }

    @Test
    @DisplayName("한 참가자의 입력은 다른 참가자를 움직이지 않는다")
    void doesNotMoveOtherParticipants() {
        // given
        trainMatch.setPressedDirections(7, Set.of(Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(participant(3)).isEqualTo(startingParticipant(3));
    }

    @Test
    @DisplayName("참가자가 아닌 플레이어의 입력은 무시한다")
    void ignoresInputFromNonParticipant() {
        // given
        trainMatch.setPressedDirections(99, Set.of(Direction.RIGHT));

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(trainMatch.participants()).containsExactly(startingParticipant(7), startingParticipant(3));
    }

    @Test
    @DisplayName("키를 모두 떼면 그 자리에 멈춘다")
    void stopsWhenAllKeysReleased() {
        // given
        walkRightFor(1_000);
        trainMatch.setPressedDirections(7, Set.of());

        // when
        trainMatch.updateGame(1_000);

        // then
        assertThat(participant(7).footPosition().x()).isEqualTo(START_X + PIXELS_PER_SECOND);
    }

    private TrainMatch.Participant participant(int playerId) {
        return trainMatch.participants().stream()
                .filter(participant -> participant.playerId() == playerId)
                .findFirst()
                .orElseThrow();
    }

    private TrainCarriage.FootPosition footOf(int playerId) {
        return participant(playerId).footPosition();
    }

    private void walkRightFor(long elapsedMillis) {
        trainMatch.setPressedDirections(7, Set.of(Direction.RIGHT));
        trainMatch.updateGame(elapsedMillis);
    }

    private TrainMatch.Participant startingParticipant(int playerId) {
        return startingParticipants.stream()
                .filter(participant -> participant.playerId() == playerId)
                .findFirst()
                .orElseThrow();
    }
}
