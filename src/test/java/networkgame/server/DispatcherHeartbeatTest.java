package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherHeartbeatTest {
    private static final long PING_INTERVAL_MILLIS = 3_000;
    private static final long RESPONSE_TIMEOUT_MILLIS = 10_000;
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("응답 없이 10초가 지나면 연결을 닫는다")
    void closesAtTimeout() {
        // given
        AtomicBoolean closed = new AtomicBoolean();
        connect(100, closed);
        join(100, "모카", 0);

        // when
        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS);

        // then
        assertThat(closed.get()).isTrue();
    }

    @Test
    @DisplayName("타임아웃 퇴장은 LEFT를 한 번만 알린다")
    void notifiesTimeoutOnce() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> remaining = connect(200);
        join(200, "구름", 1);
        sessionManager.receive(200, new ClientMsg.Pong(0));
        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS - 1_000);
        remaining.clear();

        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS);
        sessionManager.leave(100);

        // when
        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS + 1);

        // then
        assertThat(withoutReadyState(remaining)).containsExactly(new ServerMsg.Left(0));
    }

    @Test
    @DisplayName("한 연결의 종료가 실패해도 다른 시간 초과 연결을 정리한다")
    void continuesAfterCloseFailure() {
        // given
        sessionManager.register(100, new Session(new Socket(), 100, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                throw new IllegalStateException("종료 실패");
            }
        });
        join(100, "모카", 0);
        AtomicBoolean closed = new AtomicBoolean();
        connect(200, closed);
        join(200, "구름", 1);
        List<ServerMsg> observer = connect(300);
        join(300, "보리", 2);
        sessionManager.receive(300, new ClientMsg.Pong(0));
        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS - 1_000);
        observer.clear();

        // when
        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS);

        // then
        assertThat(closed.get()).isTrue();
        assertThat(withoutReadyState(observer)).containsExactly(new ServerMsg.Left(0), new ServerMsg.Left(1));
    }

    @Test
    @DisplayName("경기 중에도 PING을 보낸다")
    void pingsDuringGame() {
        // given
        List<ServerMsg> responses = startGame(new AtomicBoolean());

        // when
        dispatcherLoop.tick(PING_INTERVAL_MILLIS);

        // then
        assertThat(responses).contains(new ServerMsg.Ping(PING_INTERVAL_MILLIS));
    }

    @Test
    @DisplayName("경기 중 PONG을 받은 참가자의 연결을 유지한다")
    void acceptsPongDuringGame() {
        // given
        AtomicBoolean closed = new AtomicBoolean();
        startGame(closed);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        dispatcherLoop.tick(PING_INTERVAL_MILLIS);

        // when
        dispatcherLoop.tick(RESPONSE_TIMEOUT_MILLIS);

        // then
        assertThat(closed.get()).isFalse();
    }

    private List<ServerMsg> startGame(AtomicBoolean closed) {
        connect(300);
        join(300, "추가참가자", 2);
        List<ServerMsg> responses = connect(100, closed);
        join(100, "모카", 0);
        ready(100, true);
        long loadingId = requestStart(300, responses);
        completeLoading(100, loadingId);
        completeLoading(300, loadingId);
        responses.clear();
        return responses;
    }

    private List<ServerMsg> connect(long sessionId) {
        return connect(sessionId, new AtomicBoolean());
    }

    private List<ServerMsg> connect(long sessionId, AtomicBoolean closed) {
        List<ServerMsg> responses = new ArrayList<>();
        sessionManager.register(sessionId, new Session(new Socket(), 0L, sessionManager) {
            @Override
            public void send(ServerMsg message) {
                responses.add(message);
            }

            @Override
            public void close() {
                closed.set(true);
            }
        });
        return responses;
    }

    private void join(long sessionId, String name, int character) {
        sessionManager.receive(sessionId, new ClientMsg.Join(name, character));
        dispatcherLoop.tick(0);
    }

    private void ready(long sessionId, boolean ready) {
        sessionManager.receive(sessionId, new ClientMsg.Ready(ready));
        dispatcherLoop.tick(0);
    }

    /** READY_STATE를 뺀 응답. 준비 상태와 상관없는 메시지 순서를 확인할 때 쓴다. */
    private static List<ServerMsg> withoutReadyState(List<ServerMsg> responses) {
        return responses.stream()
                .filter(message -> !(message instanceof ServerMsg.ReadyState))
                .toList();
    }

    private long requestStart(long sessionId, List<ServerMsg> responses) {
        sessionManager.receive(sessionId, new ClientMsg.StartRequest());
        dispatcherLoop.tick(0);
        return responses.stream()
                .filter(ServerMsg.LoadGame.class::isInstance)
                .map(ServerMsg.LoadGame.class::cast)
                .findFirst()
                .orElseThrow()
                .loadingId();
    }

    /** 최소 로딩 시간이 지난 tick에 로딩 완료를 처리한다. 마지막 참가자면 그 tick에 START가 나간다. */
    private void completeLoading(long sessionId, long loadingId) {
        sessionManager.receive(sessionId, new ClientMsg.LoadComplete(loadingId));
        dispatcherLoop.tick(LoadingTiming.MIN_LOADING_MILLIS);
    }
}
