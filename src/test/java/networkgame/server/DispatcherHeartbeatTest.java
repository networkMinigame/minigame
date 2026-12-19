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
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("3초가 되기 전에는 PING을 보내지 않는다")
    void doesNotPingBeforeInterval() {
        // given
        List<ServerMsg> responses = connect(100);
        join(100, "모카", 0);
        responses.clear();

        // when
        dispatcherLoop.tick(2_999);

        // then
        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("3초가 되면 모든 입장자에게 같은 시각의 PING을 보낸다")
    void pingsJoinedPlayers() {
        // given
        List<ServerMsg> first = connect(100);
        join(100, "모카", 0);
        List<ServerMsg> second = connect(200);
        join(200, "구름", 1);
        first.clear();
        second.clear();

        // when
        dispatcherLoop.tick(3_000);

        // then
        assertThat(first).containsExactly(new ServerMsg.Ping(3_000));
        assertThat(second).containsExactly(new ServerMsg.Ping(3_000));
    }

    @Test
    @DisplayName("PING을 보낸 뒤 다시 3초가 되기 전에는 보내지 않는다")
    void waitsBeforeNextPing() {
        // given
        List<ServerMsg> responses = connect(100);
        join(100, "모카", 0);
        dispatcherLoop.tick(3_000);
        responses.clear();

        // when
        dispatcherLoop.tick(5_999);

        // then
        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("다음 3초 주기에는 새 시각의 PING을 보낸다")
    void sendsNextPing() {
        // given
        List<ServerMsg> responses = connect(100);
        join(100, "모카", 0);
        dispatcherLoop.tick(3_000);
        responses.clear();

        // when
        dispatcherLoop.tick(6_000);

        // then
        assertThat(responses).containsExactly(new ServerMsg.Ping(6_000));
    }

    @Test
    @DisplayName("입장하지 않은 연결에는 PING을 보내지 않는다")
    void doesNotPingBeforeJoin() {
        // given
        List<ServerMsg> responses = connect(100);
        dispatcherLoop.tick(0);

        // when
        dispatcherLoop.tick(3_000);

        // then
        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("퇴장한 연결에는 PING을 보내지 않는다")
    void doesNotPingDepartedPlayer() {
        // given
        List<ServerMsg> responses = connect(100);
        join(100, "모카", 0);
        leave(100);
        responses.clear();

        // when
        dispatcherLoop.tick(3_000);

        // then
        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("입장한 시각부터 첫 응답을 기다린다")
    void startsResponseWaitOnJoin() {
        // given
        connect(100);
        sessionManager.receive(100, new ClientMsg.Join("모카", 0));

        // when
        dispatcherLoop.tick(1_000);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(100)).isEqualTo(1_000L);
    }

    @Test
    @DisplayName("PONG의 전송 시각 대신 서버의 현재 처리 시각을 응답 시각으로 기록한다")
    void recordsPongProcessingTime() {
        // given
        connect(100);
        join(100, "모카", 0);
        dispatcherLoop.tick(3_000);
        sessionManager.receive(100, new ClientMsg.Pong(3_000));

        // when
        dispatcherLoop.tick(3_100);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(100)).isEqualTo(3_100L);
    }

    @Test
    @DisplayName("PONG을 보낸 참가자의 응답 시각만 갱신한다")
    void keepsOtherSessionResponseTime() {
        // given
        connect(100);
        join(100, "모카", 0);
        connect(200);
        join(200, "구름", 1);
        dispatcherLoop.tick(3_000);
        sessionManager.receive(100, new ClientMsg.Pong(3_000));

        // when
        dispatcherLoop.tick(3_100);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(200)).isZero();
    }

    @Test
    @DisplayName("입장 전 PONG은 응답 기록을 만들지 않는다")
    void ignoresPongBeforeJoin() {
        // given
        connect(100);
        sessionManager.receive(100, new ClientMsg.Pong(0));

        // when
        dispatcherLoop.tick(1_000);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(100)).isNull();
    }

    @Test
    @DisplayName("퇴장하면 응답 시각 기록도 제거한다")
    void removesResponseTimeOnLeave() {
        // given
        connect(100);
        join(100, "모카", 0);
        sessionManager.leave(100);

        // when
        dispatcherLoop.tick(1_000);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(100)).isNull();
    }

    @Test
    @DisplayName("퇴장 뒤 늦게 들어온 PONG은 응답 기록을 되살리지 않는다")
    void ignoresPongAfterLeave() {
        // given
        connect(100);
        join(100, "모카", 0);
        dispatcherLoop.tick(3_000);
        sessionManager.leave(100);
        dispatcherLoop.tick(3_100);
        sessionManager.receive(100, new ClientMsg.Pong(3_000));

        // when
        dispatcherLoop.tick(3_200);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(100)).isNull();
    }

    @Test
    @DisplayName("10초 직전에는 연결을 유지한다")
    void keepsBeforeTimeout() {
        // given
        AtomicBoolean closed = new AtomicBoolean();
        sessionManager.register(100, new Session(new Socket(), 100, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                closed.set(true);
            }
        });
        join(100, "모카", 0);

        // when
        dispatcherLoop.tick(9999);

        // then
        assertThat(closed.get()).isFalse();
    }

    @Test
    @DisplayName("응답 없이 10초가 지나면 연결을 닫는다")
    void closesAtTimeout() {
        // given
        AtomicBoolean closed = new AtomicBoolean();
        sessionManager.register(100, new Session(new Socket(), 100, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                closed.set(true);
            }
        });
        join(100, "모카", 0);

        // when
        dispatcherLoop.tick(10000);

        // then
        assertThat(closed.get()).isTrue();
    }

    @Test
    @DisplayName("PONG을 받으면 응답 대기 시간을 다시 센다")
    void pongExtendsTimeout() {
        // given
        AtomicBoolean closed = new AtomicBoolean();
        sessionManager.register(100, new Session(new Socket(), 100, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                closed.set(true);
            }
        });
        join(100, "모카", 0);
        sessionManager.receive(100, new ClientMsg.Pong(3000));
        dispatcherLoop.tick(9000);

        // when
        dispatcherLoop.tick(10000);

        // then
        assertThat(closed.get()).isFalse();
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
        dispatcherLoop.tick(9_000);
        remaining.clear();

        // when
        dispatcherLoop.tick(10_000);
        sessionManager.leave(100);
        dispatcherLoop.tick(10_001);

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
        sessionManager.register(200, new Session(new Socket(), 200, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                closed.set(true);
            }
        });
        join(200, "구름", 1);

        // when
        dispatcherLoop.tick(10_000);

        // then
        assertThat(closed.get()).isTrue();
        assertThat(dispatcherLoop.lastResponseMillis(100)).isNull();
        assertThat(dispatcherLoop.lastResponseMillis(200)).isNull();
    }

    @Test
    @DisplayName("경기 시작 뒤에도 PONG을 처리하고 PING을 전송한다")
    void maintainsHeartbeatWhilePlaying() {
        // given
        connect(300);
        join(300, "추가참가자", 2);
        List<ServerMsg> responses = connect(100);
        join(100, "모카", 0);
        ready(100, true);
        long loadingId = requestStart(300, responses);
        completeLoading(100, loadingId);
        completeLoading(300, loadingId);
        responses.clear();
        sessionManager.receive(100, new ClientMsg.Pong(0));

        // when
        dispatcherLoop.tick(3_000);

        // then
        assertThat(dispatcherLoop.lastResponseMillis(100)).isEqualTo(3_000L);
        assertThat(responses).filteredOn(ServerMsg.Ping.class::isInstance).containsExactly(new ServerMsg.Ping(3_000));
    }

    private List<ServerMsg> connect(long sessionId) {
        List<ServerMsg> responses = new ArrayList<>();
        sessionManager.register(sessionId, new Session(new Socket(), 0L, sessionManager) {
            @Override
            public void send(ServerMsg message) {
                responses.add(message);
            }

            @Override
            public void close() {}
        });
        return responses;
    }

    private void join(long sessionId, String name, int character) {
        sessionManager.receive(sessionId, new ClientMsg.Join(name, character));
        dispatcherLoop.tick(0);
    }

    private void leave(long sessionId) {
        sessionManager.leave(sessionId);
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
