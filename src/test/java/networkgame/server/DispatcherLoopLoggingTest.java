package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.net.Socket;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.game.GameManager;
import networkgame.server.lobby.Lobby;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class DispatcherLoopLoggingTest {
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());
    private final Logger lobbyLogger = (Logger) LoggerFactory.getLogger(Lobby.class);
    private final Logger logger = (Logger) LoggerFactory.getLogger(DispatcherLoop.class);
    private final ListAppender<ILoggingEvent> capturedLogs = new ListAppender<>();
    private final Logger gameLogger = (Logger) LoggerFactory.getLogger(GameManager.class);
    private Level originalGameLevel;
    private Level originalLevel;

    @BeforeEach
    void captureLogs() {
        lobbyLogger.addAppender(capturedLogs);
        originalLevel = logger.getLevel();
        originalGameLevel = gameLogger.getLevel();
        gameLogger.setLevel(Level.DEBUG);
        gameLogger.addAppender(capturedLogs);
        logger.setLevel(Level.DEBUG);
        capturedLogs.start();
        logger.addAppender(capturedLogs);
    }

    @AfterEach
    void restoreLogger() {
        lobbyLogger.detachAppender(capturedLogs);
        logger.detachAppender(capturedLogs);
        gameLogger.detachAppender(capturedLogs);
        gameLogger.setLevel(originalGameLevel);
        capturedLogs.stop();
        logger.setLevel(originalLevel);
    }

    @Test
    @DisplayName("입장하지 않은 연결의 시작 거절 사유를 기록한다")
    void logsStartFromUnjoinedSession() {
        // given
        connect(100);
        sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(capturedLogs.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage()).contains("게임 시작 거절", "sessionId=100", "reason=NOT_JOINED");
        });
    }

    @Test
    @DisplayName("인원이 부족하면 시작 거절 사유를 기록한다")
    void logsInsufficientPlayerCount() {
        // given
        join(100, "모카");
        capturedLogs.list.clear();
        sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(capturedLogs.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage()).contains("게임 시작 거절", "sessionId=100", "reason=NOT_ENOUGH_PLAYERS");
        });
    }

    @Test
    @DisplayName("방장이 아닌 참가자의 시작 거절 사유를 기록한다")
    void logsStartFromGuest() {
        // given
        join(100, "모카");
        join(200, "구름");
        capturedLogs.list.clear();
        sessionManager.receive(200, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(capturedLogs.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage())
                    .contains("게임 시작 거절", "sessionId=200", "playerId=1", "reason=NOT_HOST");
        });
    }

    @Test
    @DisplayName("경기 시작 로그에 요청자와 고른 종류, 참가자별 배정 결과를 기록한다")
    void logsStartingPositions() {
        // given
        join(100, "모카");
        join(200, "구름");
        ready(200);
        capturedLogs.list.clear();
        sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(capturedLogs.list).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage())
                    .contains(
                            "게임 시작 sessionId=100",
                            "gameType=DODGE",
                            "id=0, name=모카, character=0, x=1.5, y=1.5",
                            "id=1, name=구름, character=1, x=3.5, y=3.5");
        });
    }

    @Test
    @DisplayName("로딩 중 중복 시작은 DEBUG로 기록하고 시작 INFO를 다시 남기지 않는다")
    void logsRepeatedStartAtDebugLevel() {
        // given
        join(100, "모카");
        join(200, "구름");
        ready(200);
        sessionManager.receive(100, new ClientMsg.StartRequest());
        dispatcherLoop.tick(0);
        capturedLogs.list.clear();
        sessionManager.receive(200, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(capturedLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
            assertThat(event.getFormattedMessage())
                    .contains("게임 시작 무시", "sessionId=200", "reason=PHASE_NOT_LOBBY", "phase=LOADING");
        });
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
