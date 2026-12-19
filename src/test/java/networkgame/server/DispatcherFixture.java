package networkgame.server;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;

final class DispatcherFixture implements AutoCloseable {
    static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;

    final SessionManager sessionManager = new SessionManager();
    final DispatcherLoop dispatcherLoop;
    private final Map<Long, RecordingSession> recordingSessions = new HashMap<>();

    DispatcherFixture() {
        this(FixedIndexRandom.pickingDodge());
    }

    DispatcherFixture(RandomGenerator random) {
        dispatcherLoop = new DispatcherLoop(sessionManager, random);
    }

    List<ServerMsg> connect(long sessionId) {
        RecordingSession connection = new RecordingSession(new Socket(), sessionId, sessionManager);
        recordingSessions.put(sessionId, connection);
        sessionManager.register(sessionId, connection);
        return connection.messages;
    }

    List<ServerMsg> messages(long sessionId) {
        return recordingSessions.get(sessionId).messages;
    }

    void failOnClose(long sessionId) {
        recordingSessions.get(sessionId).failOnClose = true;
    }

    boolean isClosed(long sessionId) {
        return recordingSessions.get(sessionId).socket.isClosed();
    }

    List<ServerMsg> join(long sessionId, String name, int character) {
        return joinAt(sessionId, name, character, 0);
    }

    List<ServerMsg> joinAt(long sessionId, String name, int character, long nowMillis) {
        List<ServerMsg> responses = connect(sessionId);
        sessionManager.receive(sessionId, new ClientMsg.Join(name, character));
        dispatcherLoop.tick(nowMillis);
        return responses;
    }

    void ready(long sessionId) {
        sessionManager.receive(sessionId, new ClientMsg.Ready(true));
        dispatcherLoop.tick(0);
    }

    long requestStart(long hostId, long nowMillis) {
        sessionManager.receive(hostId, new ClientMsg.StartRequest());
        dispatcherLoop.tick(nowMillis);
        return loadingId(hostId);
    }

    long loadingId(long sessionId) {
        return firstMessage(sessionId, ServerMsg.LoadGame.class).loadingId();
    }

    <T extends ServerMsg> T firstMessage(long sessionId, Class<T> type) {
        return messages(sessionId).stream()
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst()
                .orElseThrow();
    }

    void completeLoading(long loadingId, long nowMillis, long... sessionIds) {
        for (long sessionId : sessionIds) {
            sessionManager.receive(sessionId, new ClientMsg.LoadComplete(loadingId));
        }
        dispatcherLoop.tick(nowMillis);
    }

    // 최소 로딩 시간만큼 먼저 입장해 START 시각을 0ms로 맞춘다.
    void prepareLobbyBeforeStart(long... sessionIds) {
        for (int index = 0; index < sessionIds.length; index++) {
            long sessionId = sessionIds[index];
            connect(sessionId);
            sessionManager.receive(sessionId, new ClientMsg.Join("참가자" + index, index));
            if (index > 0) {
                sessionManager.receive(sessionId, new ClientMsg.Ready(true));
            }
        }
        dispatcherLoop.tick(LOADING_START_MILLIS);
    }

    void startGameAtZero(long... sessionIds) {
        prepareLobbyBeforeStart(sessionIds);
        long loadingId = requestStart(sessionIds[0], LOADING_START_MILLIS);
        for (long sessionId : sessionIds) {
            sessionManager.receive(sessionId, new ClientMsg.Pong(0));
        }
        completeLoading(loadingId, 0, sessionIds);
    }

    @Override
    public void close() throws IOException {
        for (RecordingSession session : recordingSessions.values()) {
            session.socket.close();
        }
    }

    // Reader와 Writer를 시작하지 않고, 퇴장한 연결의 수신 내역도 검증할 수 있게 보관한다.
    private static final class RecordingSession extends Session {
        private final Socket socket;
        private final List<ServerMsg> messages = new ArrayList<>();
        private boolean failOnClose;

        RecordingSession(Socket socket, long sessionId, SessionManager sessions) {
            super(socket, sessionId, sessions);
            this.socket = socket;
        }

        @Override
        public void send(ServerMsg message) {
            messages.add(message);
        }

        @Override
        public void close() {
            if (failOnClose) {
                throw new IllegalStateException("종료 실패");
            }
            super.close();
        }
    }
}
