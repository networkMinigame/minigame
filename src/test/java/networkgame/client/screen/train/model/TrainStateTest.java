package networkgame.client.screen.train.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import networkgame.game.train.rules.TrainRules;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PassengerState;
import networkgame.protocol.PlayerPassengers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainStateTest {
    private static final GamePlayerInfo FIRST_AT_START = new GamePlayerInfo(0, "모카", 0, 640, 676);
    private static final GamePlayerInfo SECOND_AT_START = new GamePlayerInfo(1, "구름", 1, 640, 676);
    private static final int TIME_LIMIT_SECONDS =
            Math.toIntExact(Duration.ofMillis(TrainRules.TIME_LIMIT_MILLIS).toSeconds());
    private static final GamePlayerState SECOND_STANDING = new GamePlayerState(1, 640, 676, Direction.RIGHT);

    @Test
    @DisplayName("시작할 때 모든 플레이어는 받은 순서대로 START 순서와 고른 고양이를 받고 오른쪽을 보고 멈춰 있다")
    void allPlayersStartIdle() {
        // given
        TrainState state = new TrainState();

        // when
        state.start(List.of(FIRST_AT_START, SECOND_AT_START));

        // then
        assertThat(state.findAll())
                .containsExactly(
                        new TrainPlayer(0, 0, 0, 640, 676, Direction.RIGHT, false),
                        new TrainPlayer(1, 1, 1, 640, 676, Direction.RIGHT, false));
    }

    @Test
    @DisplayName("이미 시작한 뒤의 START는 명단을 바꾸지 않는다")
    void ignoresDuplicateStart() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START, SECOND_AT_START));
        state.removeByPlayerId(1);

        // when
        boolean started = state.start(List.of(FIRST_AT_START, SECOND_AT_START));

        // then
        assertThat(started).isFalse();
        assertThat(state.findAll()).extracting(TrainPlayer::playerId).containsExactly(0);
    }

    @Test
    @DisplayName("x가 바뀐 상태를 받으면 걷는 중이 된다")
    void walksWhenXChanges() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START));

        // when
        state.moveAll(List.of(new GamePlayerState(0, 630, 676, Direction.LEFT)));

        // then
        assertThat(state.findByPlayerId(0)).isEqualTo(new TrainPlayer(0, 0, 0, 630, 676, Direction.LEFT, true));
    }

    @Test
    @DisplayName("위치가 그대로인 상태를 받으면 멈춘다")
    void stopsWhenPositionStaysSame() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START));
        state.moveAll(List.of(new GamePlayerState(0, 650, 676, Direction.RIGHT)));

        // when
        state.moveAll(List.of(new GamePlayerState(0, 650, 676, Direction.RIGHT)));

        // then
        assertThat(state.findByPlayerId(0).walking()).isFalse();
    }

    @Test
    @DisplayName("걷는 중인지는 플레이어마다 따로 정한다")
    void decidesWalkingPerPlayer() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START, SECOND_AT_START));

        // when
        state.moveAll(List.of(new GamePlayerState(0, 650, 676, Direction.RIGHT), SECOND_STANDING));

        // then
        assertThat(state.findAll()).extracting(TrainPlayer::walking).containsExactly(true, false);
    }

    @Test
    @DisplayName("퇴장한 플레이어는 명단에서 빠진다")
    void removesDepartedPlayer() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START, SECOND_AT_START));

        // when
        state.removeByPlayerId(0);

        // then
        assertThat(state.findAll()).extracting(TrainPlayer::playerId).containsExactly(1);
    }

    @Test
    @DisplayName("퇴장한 플레이어의 이동 상태는 반영하지 않는다")
    void ignoresMovementOfDepartedPlayer() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START, SECOND_AT_START));
        state.removeByPlayerId(0);

        // when
        state.moveAll(List.of(new GamePlayerState(0, 650, 676, Direction.RIGHT), SECOND_STANDING));

        // then
        assertThat(state.findByPlayerId(0)).isNull();
    }

    @Test
    @DisplayName("다른 참가자가 나가도 남은 참가자의 START 순서는 그대로다")
    void keepsStartOrderAfterLeave() {
        // given
        TrainState state = new TrainState();
        state.start(List.of(FIRST_AT_START, SECOND_AT_START));

        // when
        state.removeByPlayerId(0);

        // then
        assertThat(state.findAll()).extracting(TrainPlayer::startOrder).containsExactly(1);
    }

    @Test
    @DisplayName("받은 승객 배치를 참가자별로 담는다")
    void placesPassengersForEachPlayer() {
        // given
        TrainState state = new TrainState();
        PassengerState firstPassenger = new PassengerState(0, 1, 665, 495, 585, Direction.RIGHT);
        PassengerState secondPassenger = new PassengerState(0, 2, 900, 610, 610, Direction.LEFT);
        List<PlayerPassengers> received = List.of(
                new PlayerPassengers(0, List.of(firstPassenger)), new PlayerPassengers(1, List.of(secondPassenger)));

        // when
        state.placePassengers(received);

        // then
        assertThat(state.passengersOf(1)).containsExactly(secondPassenger);
    }

    @Test
    @DisplayName("승객 배치를 받지 못한 참가자의 승객은 빈 목록이다")
    void hasNoPassengersBeforePlacement() {
        // given
        TrainState state = new TrainState();

        // when
        List<PassengerState> passengers = state.passengersOf(0);

        // then
        assertThat(passengers).isEmpty();
    }

    @Test
    @DisplayName("퇴장한 참가자의 승객 배치는 지운다")
    void removesDepartedPlayersPassengers() {
        // given
        TrainState state = new TrainState();
        PassengerState passenger = new PassengerState(0, 1, 665, 495, 585, Direction.RIGHT);
        state.placePassengers(List.of(new PlayerPassengers(0, List.of(passenger))));

        // when
        state.removeByPlayerId(0);

        // then
        assertThat(state.passengersOf(0)).isEmpty();
    }

    @Test
    @DisplayName("올리면 센 수가 1 늘어난다")
    void countUpAddsOne() {
        // given
        TrainState state = new TrainState();

        // when
        state.countUp();

        // then
        assertThat(state.localCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("내리면 센 수가 1 줄어든다")
    void countDownSubtractsOne() {
        // given
        TrainState state = new TrainState();
        state.countUp();
        state.countUp();

        // when
        state.countDown();

        // then
        assertThat(state.localCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("센 수가 0이면 내려도 0이다")
    void countDownStopsAtZero() {
        // given
        TrainState state = new TrainState();

        // when
        state.countDown();

        // then
        assertThat(state.localCount()).isZero();
    }

    @Test
    @DisplayName("타이머를 시작하기 전에는 제한 시간 전체가 남아 있다")
    void fullTimeBeforeTimerStarts() {
        // given
        TrainState state = new TrainState();

        // when
        int remaining = state.remainingSeconds(nanosOfMillis(5_000));

        // then
        assertThat(remaining).isEqualTo(TIME_LIMIT_SECONDS);
    }

    @Test
    @DisplayName("남은 시간은 지난 시간을 빼고 초 단위로 올림한다")
    void roundsRemainingSecondsUp() {
        // given
        TrainState state = new TrainState();
        state.startTimer(0);

        // when
        int remaining = state.remainingSeconds(nanosOfMillis(2_500));

        // then
        assertThat(remaining).isEqualTo(TIME_LIMIT_SECONDS - 2);
    }

    @Test
    @DisplayName("제한 시간이 지나면 남은 시간은 0초다")
    void zeroAfterTimeLimit() {
        // given
        TrainState state = new TrainState();
        state.startTimer(0);

        // when
        int remaining = state.remainingSeconds(nanosOfMillis(TrainRules.TIME_LIMIT_MILLIS + 1_000));

        // then
        assertThat(remaining).isZero();
    }

    private static long nanosOfMillis(long millis) {
        return TimeUnit.MILLISECONDS.toNanos(millis);
    }
}
