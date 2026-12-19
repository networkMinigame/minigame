package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import networkgame.protocol.ClientMsg;
import networkgame.server.game.GameManager;
import networkgame.server.game.MatchRunner;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherLoopLoggingTest {
    @AutoClose
    private final DispatcherFixture dispatcherFixture = new DispatcherFixture();

    @AutoClose
    private final LogCapture dispatcherLogCapture = new LogCapture(DispatcherLoop.class, Level.DEBUG);

    @AutoClose
    private final LogCapture gameManagerLogCapture = new LogCapture(GameManager.class, Level.INFO);

    @Test
    @DisplayName("로딩 중 중복 시작은 DEBUG로 기록하고 시작 INFO를 다시 남기지 않는다")
    void logsRepeatedStartAtDebugLevel() {
        // given
        dispatcherFixture.join(100, "모카", 0);
        dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.ready(200);
        dispatcherFixture.requestStart(100, 0);

        // when
        dispatcherFixture.sessionManager.receive(200, new ClientMsg.StartRequest());
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(dispatcherLogCapture.events()).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
            assertThat(event.getFormattedMessage())
                    .contains("게임 시작 무시", "sessionId=200", "reason=PHASE_NOT_LOBBY", "phase=LOADING");
        });
        assertThat(gameManagerLogCapture.events())
                .filteredOn(event -> event.getLevel() == Level.INFO
                        && event.getFormattedMessage().startsWith("경기 로딩 승인 sessionId="))
                .hasSize(1);
    }

    @Test
    @DisplayName("돌진 피하기 경기에서 받은 열차 답안을 무시한다")
    void ignoresTrainAnswerDuringDodge() {
        // given
        dispatcherFixture.startGameAtZero(100, 200);
        try (var matchRunnerLog = new LogCapture(MatchRunner.class, Level.DEBUG)) {
            // when
            dispatcherFixture.sessionManager.receive(100, new ClientMsg.TrainCount(2));
            dispatcherFixture.dispatcherLoop.tick(0);

            // then
            assertThat(matchRunnerLog.events())
                    .singleElement()
                    .satisfies(event -> assertThat(event.getFormattedMessage())
                            .contains("열차 답안 무시", "playerId=0", "reason=WRONG_GAME"));
        }
    }
}
