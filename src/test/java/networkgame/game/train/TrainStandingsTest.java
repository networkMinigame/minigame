package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import networkgame.game.train.TrainMatch.Participant;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.GameStanding;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainStandingsTest {
    private static final int PASSENGER_COUNT = 18;
    private static final int ONE_LESS = PASSENGER_COUNT - 1;
    private static final int ONE_MORE = PASSENGER_COUNT + 1;
    private static final int TWO_LESS = PASSENGER_COUNT - 2;
    private static final Participant MOCHA = participant(7, "모카", 0);
    private static final Participant CLOUD = participant(3, "구름", 1);
    private static final Participant STAR = participant(9, "별", 2);
    private static final Participant MOON = participant(5, "달", 3);

    @Test
    @DisplayName("정답에 가까운 참가자부터 순위를 매긴다")
    void ranksByDistanceFromAnswer() {
        // given
        List<Participant> players = List.of(MOCHA, CLOUD, STAR);
        Map<Integer, Integer> counts =
                Map.of(MOCHA.playerId(), TWO_LESS, CLOUD.playerId(), ONE_MORE, STAR.playerId(), PASSENGER_COUNT);

        // when
        List<GameStanding> standings = TrainStandings.calculate(players, PASSENGER_COUNT, counts);

        // then
        assertThat(standings).containsExactly(standing(STAR, 1), standing(CLOUD, 2), standing(MOCHA, 3));
    }

    @Test
    @DisplayName("정답보다 하나 적게 센 사람과 하나 많이 센 사람은 공동 순위다")
    void tiesForEqualDifferences() {
        // given
        List<Participant> players = List.of(MOCHA, CLOUD);
        Map<Integer, Integer> counts = Map.of(MOCHA.playerId(), ONE_LESS, CLOUD.playerId(), ONE_MORE);

        // when
        List<GameStanding> standings = TrainStandings.calculate(players, PASSENGER_COUNT, counts);

        // then
        assertThat(standings).extracting(GameStanding::rank).containsExactly(1, 1);
    }

    @Test
    @DisplayName("공동 2위가 두 명이면 다음 참가자는 4위다")
    void skipsRankAfterTie() {
        // given
        List<Participant> players = List.of(MOCHA, CLOUD, STAR, MOON);
        Map<Integer, Integer> counts = Map.of(
                MOCHA.playerId(),
                ONE_MORE,
                CLOUD.playerId(),
                TWO_LESS,
                STAR.playerId(),
                PASSENGER_COUNT,
                MOON.playerId(),
                ONE_LESS);

        // when
        List<GameStanding> standings = TrainStandings.calculate(players, PASSENGER_COUNT, counts);

        // then
        assertThat(standings).extracting(GameStanding::rank).containsExactly(1, 2, 2, 4);
    }

    @Test
    @DisplayName("답을 보내지 않은 참가자는 0을 보낸 참가자와 같은 순위다")
    void defaultsToZero() {
        // given
        List<Participant> players = List.of(MOCHA, CLOUD);
        Map<Integer, Integer> counts = Map.of(CLOUD.playerId(), 0);

        // when
        List<GameStanding> standings = TrainStandings.calculate(players, PASSENGER_COUNT, counts);

        // then
        assertThat(standings).extracting(GameStanding::rank).containsExactly(1, 1);
    }

    private static Participant participant(int id, String name, int character) {
        return new Participant(id, name, character, TrainCarriage.START, TrainCarriage.START_FACING);
    }

    private static GameStanding standing(Participant player, int rank) {
        return new GameStanding(player.playerId(), player.name(), player.character(), rank);
    }
}
