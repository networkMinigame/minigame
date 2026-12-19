package networkgame.server;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;

final class DispatcherFixture implements AutoCloseable {
    static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;

    final SessionManager sessions = new SessionManager();
    final DispatcherLoop loop = new DispatcherLoop(sessions, FixedIndexRandom.pickingDodge());
    private final Map<Long, RecordingSession> connections = new HashMap<>();

    List<ServerMsg> connect(long sessionId) {
        RecordingSession connection = new RecordingSession(new Socket(), sessionId, sessions);
        connections.put(sessionId, connection);
        sessions.register(sessionId, connection);
        return connection.messages;
    }

    List<ServerMsg> messages(long sessionId) {
        return connections.get(sessionId).messages;
    }

    void failOnClose(long sessionId) {
        connections.get(sessionId).failOnClose = true;
    }

    boolean isClosed(long sessionId) {
        return connections.get(sessionId).socket.isClosed();
    }

    List<ServerMsg> join(long sessionId, String name, int character) {
        List<ServerMsg> responses = connect(sessionId);
        sessions.receive(sessionId, new ClientMsg.Join(name, character));
        loop.tick(0);
        return responses;
    }

    void ready(long sessionId) {
        sessions.receive(sessionId, new ClientMsg.Ready(true));
        loop.tick(0);
    }

    long requestStart(long hostId, long nowMillis) {
        sessions.receive(hostId, new ClientMsg.StartRequest());
        loop.tick(nowMillis);
        return loadingId(hostId);
    }

    long loadingId(long sessionId) {
        return messages(sessionId).stream()
                .filter(ServerMsg.LoadGame.class::isInstance)
                .map(ServerMsg.LoadGame.class::cast)
                .findFirst()
                .orElseThrow()
                .loadingId();
    }

    void completeLoading(long loadingId, long nowMillis, long... sessionIds) {
        for (long sessionId : sessionIds) {
            sessions.receive(sessionId, new ClientMsg.LoadComplete(loadingId));
        }
        loop.tick(nowMillis);
    }

    // 이동과 결과 테스트에서 START 시각을 0ms로 맞춘다.
    void prepareLobbyBeforeStart(long... sessionIds) {
        for (int index = 0; index < sessionIds.length; index++) {
            long sessionId = sessionIds[index];
            connect(sessionId);
            sessions.receive(sessionId, new ClientMsg.Join("참가자" + index, index));
            if (index > 0) {
                sessions.receive(sessionId, new ClientMsg.Ready(true));
            }
        }
        loop.tick(LOADING_START_MILLIS);
    }

    void startGameAtZero(long... sessionIds) {
        prepareLobbyBeforeStart(sessionIds);
        long loadingId = requestStart(sessionIds[0], LOADING_START_MILLIS);
        for (long sessionId : sessionIds) {
            sessions.receive(sessionId, new ClientMsg.Pong(0));
        }
        completeLoading(loadingId, 0, sessionIds);
    }

    @Override
    public void close() throws IOException {
        for (RecordingSession session : connections.values()) {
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
