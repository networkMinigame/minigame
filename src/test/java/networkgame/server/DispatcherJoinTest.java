package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherJoinTest {
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("입장 전 연결에는 다른 참가자의 퇴장 알림을 보내지 않는다")
    void skipsUnjoinedConnectionWhenNotifyingLeave() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> pending = connect(200);

        // when
        leave(100);

        // then
        assertThat(pending).isEmpty();
    }

    @Test
    @DisplayName("같은 tick에 퇴장 다음으로 입장한 참가자는 앞선 퇴장 알림을 받지 않는다")
    void skipsNewcomerJoinedAfterLeaveInSameTick() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> remaining = connect(200);
        join(200, "구름", 1);
        List<ServerMsg> newcomer = connect(300);

        // when
        sessionManager.leave(100);
        sessionManager.receive(300, new ClientMsg.Join("보리", 2));
        dispatcherLoop.tick(0);

        // then
        assertThat(remaining).contains(new ServerMsg.Left(0));
        assertThat(newcomer).doesNotContain(new ServerMsg.Left(0));
    }

    @Test
    @DisplayName("입장 거절 뒤 같은 연결에서 대기 중인 JOIN은 무시한다")
    void ignoresQueuedJoinAfterRejection() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> responses = connect(500);
        sessionManager.receive(500, new ClientMsg.Join("모카", 0));
        sessionManager.receive(500, new ClientMsg.Join("구름", 1));

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(responses).containsExactly(new ServerMsg.Reject(RejectReason.NAME_TAKEN));
    }

    @Test
    @DisplayName("경기 시작 후 퇴장해 빈자리가 생겨도 신규 입장은 거절한다")
    void continuesAfterStartAndLeave() {
        // given
        connect(300);
        join(300, "추가참가자", 2);
        List<ServerMsg> first = connect(100);
        join(100, "모카", 0);
        ready(100, true);
        long loadingId = requestStart(300, first);
        completeLoading(100, loadingId);
        completeLoading(300, loadingId);
        leave(100);
        List<ServerMsg> newcomer = connect(200);

        // when
        join(200, "구름", 1);

        // then
        assertThat(newcomer).containsExactly(new ServerMsg.Reject(RejectReason.GAME_STARTED));
    }

    @Test
    @DisplayName("로딩이 취소되면 방장을 뺀 참가자의 준비를 풀고 READY_STATE로 알린다")
    void resetsReadyWhenLoadingCancelled() {
        // given
        List<ServerMsg> host = connect(100);
        join(100, "모카", 0);
        connect(200);
        join(200, "구름", 1);
        ready(200, true);
        long loadingId = requestStart(100, host);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        sessionManager.receive(200, new ClientMsg.Pong(0));
        dispatcherLoop.tick(9_000);
        host.clear();

        // when
        dispatcherLoop.tick(10_000);

        // then
        assertThat(host)
                .containsExactly(new ServerMsg.LoadingCancelled(loadingId), new ServerMsg.ReadyState(0, List.of(0)));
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
