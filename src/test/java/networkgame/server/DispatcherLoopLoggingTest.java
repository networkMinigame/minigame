package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import networkgame.protocol.ClientMsg;
import networkgame.server.game.GameManager;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherLoopLoggingTest {
    @AutoClose
    private final DispatcherFixture fixture = new DispatcherFixture();

    @AutoClose
    private final LogCapture dispatcherLogs = new LogCapture(DispatcherLoop.class, Level.DEBUG);

    @AutoClose
    private final LogCapture gameLogs = new LogCapture(GameManager.class, Level.INFO);

    @Test
    @DisplayName("로딩 중 중복 시작은 DEBUG로 기록하고 시작 INFO를 다시 남기지 않는다")
    void logsRepeatedStartAtDebugLevel() {
        // given
        fixture.join(100, "모카", 0);
        fixture.join(200, "구름", 1);
        fixture.ready(200);
        fixture.requestStart(100, 0);

        // when
        fixture.sessions.receive(200, new ClientMsg.StartRequest());
        fixture.loop.tick(0);

        // then
        assertThat(dispatcherLogs.events()).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
            assertThat(event.getFormattedMessage())
                    .contains("게임 시작 무시", "sessionId=200", "reason=PHASE_NOT_LOBBY", "phase=LOADING");
        });
        assertThat(gameLogs.events())
                .filteredOn(event -> event.getLevel() == Level.INFO
                        && event.getFormattedMessage().startsWith("경기 로딩 승인 sessionId="))
                .hasSize(1);
    }
}
