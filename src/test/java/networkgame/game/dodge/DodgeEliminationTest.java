package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Random;
import java.util.Set;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeEliminationTest {
    private static final int REMAINING_ID = 7;
    private static final int ELIMINATED_ID = 9;
    private static final long WAVE_INTERVAL_MILLIS = 3_000;

    @Test
    @DisplayName("목숨이 0이면 탈락 시각을 기록하고 이미 누른 입력과 이후 입력으로도 움직이지 않는다")
    void freezesParticipantAfterLastHit() {
        // given
        DodgeMatch match = match();
        match.updateGame(WAVE_INTERVAL_MILLIS);
        match.updateGame(WAVE_INTERVAL_MILLIS);
        match.setPressedDirections(ELIMINATED_ID, Set.of(Direction.DOWN));

        // when
        match.updateGame(WAVE_INTERVAL_MILLIS);
        GamePlayerState eliminated = stateOf(match, ELIMINATED_ID);
        match.updateGame(100);
        GamePlayerState afterHeldInput = stateOf(match, ELIMINATED_ID);
        match.setPressedDirections(ELIMINATED_ID, Set.of(Direction.LEFT));
        match.updateGame(100);

        // then
        assertThat(eliminated.lives()).isZero();
        assertThat(afterHeldInput).isEqualTo(eliminated);
        assertThat(stateOf(match, ELIMINATED_ID)).isEqualTo(eliminated);
        assertThat(match.eliminationTimes())
                .containsOnlyKeys(ELIMINATED_ID)
                .containsEntry(ELIMINATED_ID, 3 * WAVE_INTERVAL_MILLIS);
    }

    @Test
    @DisplayName("같은 참가자의 퇴장이 반복돼도 최초 탈락 시각을 보존한다")
    void keepsFirstEliminationTimeOnRepeatedDeparture() {
        // given
        DodgeMatch match = match();
        match.updateGame(200);

        // when
        match.eliminateDepartingParticipant(ELIMINATED_ID);
        match.updateGame(100);
        match.eliminateDepartingParticipant(ELIMINATED_ID);

        // then
        assertThat(match.eliminationTimes()).containsOnlyKeys(ELIMINATED_ID).containsEntry(ELIMINATED_ID, 200L);
    }

    private static GamePlayerState stateOf(DodgeMatch match, int playerId) {
        return match.playerMoveStates().stream()
                .filter(state -> state.id() == playerId)
                .findFirst()
                .orElseThrow();
    }

    private static DodgeMatch match() {
        // 매 웨이브 첫 강아지가 3번 열을 따라 아래로 달리므로 9번만 맞는다.
        Random random = new Random(0) {
            @Override
            public int nextInt(int bound) {
                return switch (bound) {
                    case 3 -> 2;
                    case 5 -> 3;
                    default -> 0;
                };
            }
        };
        return new DodgeMatch(
                List.of(
                        new PlayerInfo(REMAINING_ID, "구름", 0, 0, 0, Direction.DOWN),
                        new PlayerInfo(ELIMINATED_ID, "모카", 1, 0, 0, Direction.DOWN)),
                random);
    }
}
