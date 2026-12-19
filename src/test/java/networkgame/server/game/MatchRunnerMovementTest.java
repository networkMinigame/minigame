package networkgame.server.game;

import static networkgame.server.game.MatchRunnerFixture.SEND_INTERVAL;
import static networkgame.server.game.MatchRunnerFixture.message;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import java.util.List;
import java.util.Set;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MatchRunnerMovementTest {
    private final MatchRunnerFixture fixture = new MatchRunnerFixture();
    private static final long ONE_CELL_MILLIS = 500;

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("세션 ID에 해당하는 참가자만 움직인다")
    void routesMovement(int count) {
        // given
        fixture.start(count);
        List<GamePlayerState> before = fixture.manager.playingGame().playerMoveStates();
        fixture.match.forwardMoveInputToGame(
                fixture.sessions().getLast(), new ClientMsg.GameMoveInput(Set.of(Direction.UP)));

        // when
        List<GamePlayerState> after = fixture.playersAt(ONE_CELL_MILLIS);

        // then
        assertThat(after.subList(0, count - 1)).isEqualTo(before.subList(0, count - 1));
        assertThat(after.getLast().y()).isCloseTo(before.getLast().y() - 1, offset(0.000001));
    }

    @Test
    @DisplayName("미입장자의 이동 입력을 무시한다")
    void ignoresUnjoinedInput() {
        // given
        fixture.start(2);
        List<GamePlayerState> before = fixture.manager.playingGame().playerMoveStates();
        fixture.match.forwardMoveInputToGame(900, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));

        // when
        List<GamePlayerState> after = fixture.playersAt(ONE_CELL_MILLIS);

        // then
        assertThat(after).isEqualTo(before);
    }

    @Test
    @DisplayName("같은 시각으로 다시 갱신해도 이동하지 않는다")
    void doesNotAdvanceTwice() {
        // given
        fixture.start(2);
        moveRight();
        fixture.match.updateCurrentGame(ONE_CELL_MILLIS);
        List<GamePlayerState> before = fixture.manager.playingGame().playerMoveStates();

        // when
        fixture.match.updateCurrentGame(ONE_CELL_MILLIS);

        // then
        assertThat(fixture.manager.playingGame().playerMoveStates()).isEqualTo(before);
    }

    @Test
    @DisplayName("첫 이동에 로딩 대기 시간을 포함하지 않는다")
    void startsClockOnStart() {
        // given
        fixture.completeLoading(2);
        long startedAt = 4_000;
        fixture.match.startLoadedGame(startedAt);
        double startX =
                fixture.manager.playingGame().playerMoveStates().getFirst().x();
        moveRight();

        // when
        GamePlayerState player = fixture.playersAt(startedAt + ONE_CELL_MILLIS).getFirst();

        // then
        assertThat(player.x()).isEqualTo(startX + 1);
    }

    @Test
    @DisplayName("방향키를 놓으면 이동을 멈춘다")
    void stopsOnRelease() {
        // given
        fixture.start(2);
        moveRight();
        double previousX = fixture.playersAt(ONE_CELL_MILLIS).getFirst().x();
        fixture.match.forwardMoveInputToGame(100, new ClientMsg.GameMoveInput(Set.of()));

        // when
        GamePlayerState player = fixture.playersAt(2 * ONE_CELL_MILLIS).getFirst();

        // then
        assertThat(player.x()).isEqualTo(previousX);
    }

    @ParameterizedTest
    @ValueSource(longs = {SEND_INTERVAL, 10_000})
    @DisplayName("퇴장 시각을 탈락 기록에 남긴다")
    void recordsDeparture(long nowMillis) {
        // given
        fixture.start(3);
        fixture.match.updateCurrentGame(nowMillis);
        fixture.joined.remove(101L);

        // when
        fixture.match.participantLeft(101, 1);

        // then
        DodgeMatch dodge = (DodgeMatch) fixture.manager.playingGame();
        assertThat(dodge.eliminationTimes()).containsOnlyKeys(1).containsEntry(1, nowMillis);
    }

    @Test
    @DisplayName("퇴장자는 주기 메시지 수신자에서 빠진다")
    void excludesDepartedRecipient() {
        // given
        departDuringThreePlayerGame();

        // when
        List<Outbound> states = fixture.match.gameStatesIfDue(SEND_INTERVAL);

        // then
        assertThat(states)
                .extracting(MatchRunnerFixture::recipients)
                .containsExactly(List.of(100L, 102L), List.of(100L, 102L));
    }

    @Test
    @DisplayName("퇴장자는 이동 상태 목록에서 빠진다")
    void excludesDepartedPlayer() {
        // given
        departDuringThreePlayerGame();

        // when
        List<Outbound> states = fixture.match.gameStatesIfDue(SEND_INTERVAL);

        // then
        ServerMsg.GameMoveState moves = (ServerMsg.GameMoveState) message(states.getFirst());
        assertThat(moves.players()).extracting(GamePlayerState::id).containsExactly(0, 2);
    }

    private void moveRight() {
        fixture.match.forwardMoveInputToGame(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
    }

    private void departDuringThreePlayerGame() {
        fixture.start(3);
        fixture.match.updateCurrentGame(SEND_INTERVAL);
        fixture.joined.remove(101L);
        fixture.match.participantLeft(101, 1);
    }
}
