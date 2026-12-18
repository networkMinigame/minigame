package networkgame.client.minigame.train.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainStateTest {
    private static final GamePlayerState FIRST_AT_START = new GamePlayerState(0, 640, 676, Direction.RIGHT);
    private static final GamePlayerState SECOND_AT_START = new GamePlayerState(1, 640, 676, Direction.RIGHT);

    @Test
    @DisplayName("시작할 때 모든 플레이어는 받은 순서대로 멈춰 있다")
    void allPlayersStartIdle() {
        // given
        TrainState state = new TrainState(List.of(FIRST_AT_START, SECOND_AT_START));

        // when
        List<TrainPlayer> players = state.findAll();

        // then
        assertThat(players)
                .containsExactly(
                        new TrainPlayer(0, 640, 676, Direction.RIGHT, false),
                        new TrainPlayer(1, 640, 676, Direction.RIGHT, false));
    }

    @Test
    @DisplayName("x가 바뀐 상태를 받으면 걷는 중이 된다")
    void walksWhenXChanges() {
        // given
        TrainState state = new TrainState(List.of(FIRST_AT_START));

        // when
        state.moveAll(List.of(new GamePlayerState(0, 630, 676, Direction.LEFT)));

        // then
        assertThat(state.findByPlayerId(0)).isEqualTo(new TrainPlayer(0, 630, 676, Direction.LEFT, true));
    }

    @Test
    @DisplayName("위치가 그대로인 상태를 받으면 멈춘다")
    void stopsWhenPositionStaysSame() {
        // given
        TrainState state = new TrainState(List.of(FIRST_AT_START));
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
        TrainState state = new TrainState(List.of(FIRST_AT_START, SECOND_AT_START));

        // when
        state.moveAll(List.of(new GamePlayerState(0, 650, 676, Direction.RIGHT), SECOND_AT_START));

        // then
        assertThat(state.findAll()).extracting(TrainPlayer::walking).containsExactly(true, false);
    }
}
