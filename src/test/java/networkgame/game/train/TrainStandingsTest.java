package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.List;
import java.util.SplittableRandom;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.Direction;
import networkgame.protocol.GameStanding;
import networkgame.protocol.PlayerInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainStandingsTest {
    private static final PlayerInfo MOCHA = new PlayerInfo(7, "모카", 0, 0, 0, Direction.DOWN);
    private static final PlayerInfo CLOUD = new PlayerInfo(3, "구름", 1, 0, 0, Direction.DOWN);
    private static final PlayerInfo STAR = new PlayerInfo(9, "별", 2, 0, 0, Direction.DOWN);
    private static final PlayerInfo MOON = new PlayerInfo(5, "달", 3, 0, 0, Direction.DOWN);

    private final TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));
    private final int answer = match.passengerCount();

    @Test
    @DisplayName("정답과의 차이가 같으면 공동 순위를 주고 다음 순위를 건너뛴다")
    void sharesRankForEqualDifferences() {
        // given
        TrainMatch fourPlayers = new TrainMatch(List.of(MOCHA, CLOUD, STAR, MOON), new SplittableRandom(2));
        int passengerCount = fourPlayers.passengerCount();
        fourPlayers.submitCount(MOCHA.id(), passengerCount + 1);
        fourPlayers.submitCount(CLOUD.id(), passengerCount + 2);
        fourPlayers.submitCount(STAR.id(), passengerCount);
        fourPlayers.submitCount(MOON.id(), passengerCount - 1);

        // when
        fourPlayers.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // then
        assertThat(fourPlayers.standings())
                .containsExactly(
                        new GameStanding(9, "별", 2, 1),
                        new GameStanding(7, "모카", 0, 2),
                        new GameStanding(5, "달", 3, 2),
                        new GameStanding(3, "구름", 1, 4));
    }

    @Test
    @DisplayName("마감 전에 마지막으로 받은 답으로 순위를 정한다")
    void usesLastCount() {
        // given
        match.submitCount(MOCHA.id(), answer);
        match.submitCount(CLOUD.id(), answer - 1);

        // when
        match.submitCount(MOCHA.id(), answer - 2);
        match.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(CLOUD.id());
    }

    @Test
    @DisplayName("답을 보내지 않은 참가자는 0을 보낸 참가자와 같은 순위다")
    void defaultsToZero() {
        // given
        match.submitCount(CLOUD.id(), 0);

        // when
        match.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // then
        assertThat(match.standings()).extracting(GameStanding::rank).containsExactly(1, 1);
    }

    @Test
    @DisplayName("마감 뒤 새 답이 와도 순위가 바뀌지 않는다")
    void ignoresLateCount() {
        // given
        match.submitCount(MOCHA.id(), answer - 1);
        match.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // when
        match.submitCount(CLOUD.id(), answer);

        // then
        assertThat(winnerIds()).containsExactly(MOCHA.id());
    }

    @Test
    @DisplayName("음수로는 기존 답을 덮어쓸 수 없다")
    void ignoresNegativeCount() {
        // given
        match.submitCount(CLOUD.id(), answer);

        // when
        match.submitCount(CLOUD.id(), -1);
        match.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(CLOUD.id());
    }

    @Test
    @DisplayName("모두 답을 보냈어도 마감 전에는 순위를 조회할 수 없다")
    void hidesStandingsUntilTimeUp() {
        // given
        match.submitCount(MOCHA.id(), answer);
        match.submitCount(CLOUD.id(), answer);

        // when & then
        assertThatIllegalStateException().isThrownBy(match::standings);
    }

    private List<Integer> winnerIds() {
        return match.standings().stream()
                .filter(standing -> standing.rank() == 1)
                .map(GameStanding::playerId)
                .toList();
    }
}
