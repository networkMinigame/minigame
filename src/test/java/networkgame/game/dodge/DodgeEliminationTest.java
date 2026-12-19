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
    private static final long LAST_HIT_MILLIS = 7_700;

    @Test
    @DisplayName("마지막 목숨을 잃은 시각을 탈락 시각으로 기록한다")
    void recordsEliminationTimeWhenLivesReachZero() {
        // given
        DodgeMatch match = matchBeforeLastHit();

        // when
        match.updateGame(200);

        // then
        assertThat(stateOf(match, ELIMINATED_ID).lives()).isZero();
        assertThat(match.eliminationTimes())
                .containsOnlyKeys(ELIMINATED_ID)
                .containsEntry(ELIMINATED_ID, LAST_HIT_MILLIS);
    }

    @Test
    @DisplayName("탈락 전에 누른 이동 입력이 남아 있어도 탈락 위치를 유지한다")
    void ignoresInputHeldAtElimination() {
        // given
        DodgeMatch match = matchBeforeLastHit();
        match.setPressedDirections(ELIMINATED_ID, Set.of(Direction.RIGHT));
        match.updateGame(200);
        GamePlayerState eliminated = stateOf(match, ELIMINATED_ID);

        // when
        match.updateGame(100);

        // then
        assertThat(eliminated.lives()).isZero();
        assertThat(stateOf(match, ELIMINATED_ID)).isEqualTo(eliminated);
    }

    @Test
    @DisplayName("탈락 뒤 도착한 새 이동 입력을 무시한다")
    void ignoresNewInputAfterElimination() {
        // given
        DodgeMatch match = matchBeforeLastHit();
        match.updateGame(200);
        GamePlayerState eliminated = stateOf(match, ELIMINATED_ID);

        // when
        match.setPressedDirections(ELIMINATED_ID, Set.of(Direction.LEFT));
        match.updateGame(100);

        // then
        assertThat(eliminated.lives()).isZero();
        assertThat(stateOf(match, ELIMINATED_ID)).isEqualTo(eliminated);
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

    private static DodgeMatch matchBeforeLastHit() {
        DodgeMatch match = match();
        match.updateGame(WAVE_INTERVAL_MILLIS);
        match.updateGame(WAVE_INTERVAL_MILLIS);
        match.updateGame(1_500);
        return match;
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
