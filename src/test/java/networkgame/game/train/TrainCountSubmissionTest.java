package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ch.qos.logback.classic.Level;
import java.util.List;
import java.util.SplittableRandom;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.protocol.Direction;
import networkgame.protocol.GameStanding;
import networkgame.protocol.PlayerInfo;
import networkgame.server.LogCapture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainCountSubmissionTest {
    private static final PlayerInfo MOCHA = new PlayerInfo(7, "모카", 0, 0, 0, Direction.DOWN);
    private static final PlayerInfo CLOUD = new PlayerInfo(3, "구름", 1, 0, 0, Direction.DOWN);

    private final TrainMatch trainMatch = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));
    private final int answer = trainMatch.passengerCount();

    @Test
    @DisplayName("마감 전에 마지막으로 받은 답으로 순위를 정한다")
    void usesLastCount() {
        // given
        trainMatch.submitCount(MOCHA.id(), answer);
        trainMatch.submitCount(CLOUD.id(), answer - 1);

        // when
        trainMatch.submitCount(MOCHA.id(), answer - 2);
        trainMatch.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(CLOUD.id());
    }

    @Test
    @DisplayName("마감 뒤 답안을 무시하면 숫자를 노출하지 않고 참가자와 사유만 기록한다")
    void logsLateSubmissionWithoutCount() {
        // given
        trainMatch.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);
        try (LogCapture logs = new LogCapture(TrainMatch.class, Level.DEBUG)) {
            // when
            trainMatch.submitCount(CLOUD.id(), 12345);

            // then
            assertThat(logs.events()).singleElement().satisfies(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
                assertThat(event.getFormattedMessage())
                        .contains("playerId=" + CLOUD.id(), "reason=TIME_UP")
                        .doesNotContain("12345");
            });
        }
    }

    @Test
    @DisplayName("마감 뒤 새 답이 와도 순위가 바뀌지 않는다")
    void ignoresLateCount() {
        // given
        trainMatch.submitCount(MOCHA.id(), answer - 1);
        trainMatch.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // when
        trainMatch.submitCount(CLOUD.id(), answer);

        // then
        assertThat(winnerIds()).containsExactly(MOCHA.id());
    }

    @Test
    @DisplayName("음수로는 기존 답을 덮어쓸 수 없다")
    void ignoresNegativeCount() {
        // given
        trainMatch.submitCount(CLOUD.id(), answer);

        // when
        trainMatch.submitCount(CLOUD.id(), -1);
        trainMatch.updateGame(TrainCarriage.TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(CLOUD.id());
    }

    @Test
    @DisplayName("모두 답을 보냈어도 마감 전에는 순위를 조회할 수 없다")
    void hidesStandingsUntilTimeUp() {
        // given
        trainMatch.submitCount(MOCHA.id(), answer);
        trainMatch.submitCount(CLOUD.id(), answer);

        // when
        Throwable failure = catchThrowable(trainMatch::standings);

        // then
        assertThat(failure).isInstanceOf(IllegalStateException.class);
    }

    private List<Integer> winnerIds() {
        return trainMatch.standings().stream()
                .filter(standing -> standing.rank() == 1)
                .map(GameStanding::playerId)
                .toList();
    }
}
