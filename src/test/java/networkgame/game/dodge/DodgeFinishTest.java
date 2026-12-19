package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Random;
import java.util.Set;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeFinishTest {
    private static final long WAVE_INTERVAL_MILLIS = 3_000;

    @Test
    @DisplayName("마지막 두 참가자가 함께 탈락하면 승자 없이 종료하고 결과와 경기 상태를 보존한다")
    void finishesWithoutWinnerWhenLastPlayersAreEliminatedTogether() {
        // given
        DodgeMatch match = new DodgeMatch(
                List.of(
                        new PlayerInfo(7, "구름", 0, 0, 0, Direction.DOWN),
                        new PlayerInfo(9, "모카", 1, 0, 0, Direction.DOWN)),
                wavesThroughBothPlayers());
        match.updateGame(WAVE_INTERVAL_MILLIS);
        match.updateGame(WAVE_INTERVAL_MILLIS);
        assertThat(match.resultIfReady()).isEmpty();

        // when
        match.updateGame(WAVE_INTERVAL_MILLIS);
        ServerMsg.GameResult result = match.resultIfReady().orElseThrow();
        DodgeMatch.Outcome outcome = match.outcome().orElseThrow();
        var finalStates = match.playerMoveStates();
        var finalDogs = match.dogCharges();
        var finalEliminations = match.eliminationTimes();
        match.setPressedDirections(7, Set.of(Direction.RIGHT));
        match.eliminateDepartingParticipant(9);
        match.updateGame(WAVE_INTERVAL_MILLIS);

        // then
        assertThat(outcome.finishReason()).isEqualTo(DodgeMatch.FinishReason.NO_SURVIVORS);
        assertThat(outcome.winnerId()).isEmpty();
        assertThat(finalStates).extracting(GamePlayerState::lives).containsExactly(0, 0);
        assertThat(finalEliminations).containsEntry(7, 9_000L).containsEntry(9, 9_000L);
        assertThat(match.playerMoveStates()).isEqualTo(finalStates);
        assertThat(match.dogCharges()).isEqualTo(finalDogs);
        assertThat(match.eliminationTimes()).isEqualTo(finalEliminations);
        assertThat(result.gameType()).isEqualTo(MiniGameType.DODGE);
        assertThat(result.standings())
                .containsExactlyInAnyOrder(new GameStanding(7, "구름", 0, 2), new GameStanding(9, "모카", 1, 2));
        assertThat(match.resultIfReady()).contains(result);
    }

    /** 매 웨이브가 아래쪽으로 돌진하며 두 참가자가 있는 1번과 3번 열을 지난다. */
    private static Random wavesThroughBothPlayers() {
        return new Random(0) {
            private int draw;

            @Override
            public int nextInt(int bound) {
                return switch (draw++ % 7) {
                    case 0, 3 -> 2;
                    case 1 -> 1;
                    default -> 0;
                };
            }
        };
    }
}
