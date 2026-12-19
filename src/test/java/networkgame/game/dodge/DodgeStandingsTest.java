package networkgame.game.dodge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import networkgame.protocol.Direction;
import networkgame.protocol.GameStanding;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeStandingsTest {
    @Test
    @DisplayName("승자가 1위이며 같은 시각의 탈락자는 공동 순위와 그다음 건너뛴 순위를 받는다")
    void assignsSharedRanksAndSkipsTheOccupiedPlaces() {
        // given
        List<PlayerInfo> roster = List.of(player(4), player(2), player(7), player(5));
        Map<Integer, Long> eliminations = Map.of(4, 100L, 7, 200L, 2, 200L);

        // when
        List<GameStanding> standings = DodgeStandings.calculate(roster, eliminations, OptionalInt.of(5));

        // then
        assertThat(standings).containsExactly(standing(5, 1), standing(2, 2), standing(7, 2), standing(4, 4));
    }

    @Test
    @DisplayName("우승자 없이 종료하면 1위를 비우고 마지막 동시 탈락자를 공동 2위로 기록한다")
    void leavesFirstPlaceVacantWithoutWinner() {
        // given
        List<PlayerInfo> roster = List.of(player(4), player(2), player(7));
        Map<Integer, Long> eliminations = Map.of(4, 100L, 7, 200L, 2, 200L);

        // when
        List<GameStanding> standings = DodgeStandings.calculate(roster, eliminations, OptionalInt.empty());

        // then
        assertThat(standings).containsExactly(standing(2, 2), standing(7, 2), standing(4, 4));
    }

    @Test
    @DisplayName("탈락 기록이 빠지면 해당 참가자 ID를 알려준다")
    void reportsPlayerIdWhenEliminationTimeIsMissing() {
        // given
        List<PlayerInfo> roster = List.of(player(4), player(7));

        // when
        Throwable failure = catchThrowable(() -> DodgeStandings.calculate(roster, Map.of(), OptionalInt.of(4)));

        // then
        assertThat(failure).isInstanceOf(IllegalStateException.class).hasMessage("탈락 기록이 없는 참가자 ID 7");
    }

    private static PlayerInfo player(int id) {
        return new PlayerInfo(id, "참가자" + id, id % 4, 0, 0, Direction.DOWN);
    }

    private static GameStanding standing(int id, int rank) {
        return new GameStanding(id, "참가자" + id, id % 4, rank);
    }
}
