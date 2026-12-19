package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import java.net.Socket;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.game.GameManager;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherLoopLoggingTest {
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @AutoClose
    private final LogCapture dispatcherLogs = new LogCapture(DispatcherLoop.class, Level.DEBUG);

    @AutoClose
    private final LogCapture gameLogs = new LogCapture(GameManager.class, Level.INFO);

    @Test
    @DisplayName("로딩 중 중복 시작은 DEBUG로 기록하고 시작 INFO를 다시 남기지 않는다")
    void logsRepeatedStartAtDebugLevel() {
        // given
        join(100, "모카");
        join(200, "구름");
        ready(200);
        sessionManager.receive(100, new ClientMsg.StartRequest());
        dispatcherLoop.tick(0);
        sessionManager.receive(200, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(dispatcherLogs.events()).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
            assertThat(event.getFormattedMessage())
                    .contains("게임 시작 무시", "sessionId=200", "reason=PHASE_NOT_LOBBY", "phase=LOADING");
        });
        assertThat(gameLogs.events())
                .filteredOn(event -> event.getLevel() == Level.INFO
                        && event.getFormattedMessage().startsWith("게임 시작 sessionId="))
                .hasSize(1);
    }

    private void connect(long sessionId) {
        sessionManager.register(sessionId, new Session(new Socket(), sessionId, sessionManager) {
            @Override
            public void send(ServerMsg serverMsg) {}
        });
    }

    private void join(long sessionId, String name) {
        connect(sessionId);
        sessionManager.receive(sessionId, new ClientMsg.Join(name, 0));
        dispatcherLoop.tick(0);
    }

    private void ready(long sessionId) {
        sessionManager.receive(sessionId, new ClientMsg.Ready(true));
        dispatcherLoop.tick(0);
    }
}
