package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherGameStartTest {
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("시작 요청 직전에 승인한 이동은 LOAD_GAME보다 먼저 보낸다")
    void sendsPendingMoveBeforeLoadGame() {
        // given
        List<ServerMsg> first = connect(100);
        join(100, "모카", 0);
        connect(200);
        join(200, "구름", 1);
        ready(200, true);
        first.clear();
        sessionManager.receive(200, new ClientMsg.Move(100, 200, Direction.DOWN));
        sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(first).hasExactlyElementsOfTypes(ServerMsg.Moved.class, ServerMsg.LoadGame.class);
    }

    @Test
    @DisplayName("로딩 중 참가자가 나가면 남은 입장자에게 LEFT 다음 LOADING_CANCELLED를 보낸다")
    void cancelsLoadingWhenParticipantLeaves() {
        // given
        List<ServerMsg> first = connect(100);
        join(100, "모카", 0);
        List<ServerMsg> remaining = connect(200);
        join(200, "구름", 1);
        ready(200, true);
        long loadingId = requestStart(100, first);
        remaining.clear();

        // when
        leave(100);

        // then
        assertThat(remaining)
                .containsExactly(
                        new ServerMsg.Left(0),
                        new ServerMsg.LoadingCancelled(loadingId),
                        new ServerMsg.ReadyState(1, List.of(1)));
    }

    @Test
    @DisplayName("10초가 된 tick에 들어온 마지막 로딩 완료로는 경기를 시작하지 않는다")
    void ignoresLoadCompleteAtTimeout() {
        // given
        List<ServerMsg> first = connect(100);
        join(100, "모카", 0);
        List<ServerMsg> second = connect(200);
        join(200, "구름", 1);
        ready(200, true);
        long loadingId = requestStart(100, first);
        completeLoading(100, loadingId);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        sessionManager.receive(200, new ClientMsg.Pong(0));
        dispatcherLoop.tick(9_000);
        first.clear();
        second.clear();

        // when
        sessionManager.receive(200, new ClientMsg.LoadComplete(loadingId));
        dispatcherLoop.tick(10_000);

        // then
        assertThat(withoutReadyState(first)).containsExactly(new ServerMsg.LoadingCancelled(loadingId));
        assertThat(withoutReadyState(second)).containsExactly(new ServerMsg.LoadingCancelled(loadingId));
    }

    @Test
    @DisplayName("경기 시작 후 퇴장한 참가자는 LEFT로 알린다")
    void removesPlayerLeavingAfterStart() {
        // given
        List<ServerMsg> first = connect(100);
        join(100, "모카", 0);
        List<ServerMsg> remaining = connect(200);
        join(200, "구름", 1);
        ready(200, true);
        long loadingId = requestStart(100, first);
        completeLoading(100, loadingId);
        completeLoading(200, loadingId);
        remaining.clear();

        // when
        sessionManager.leave(100);
        dispatcherLoop.tick(2_001);

        // then
        assertThat(withoutReadyState(remaining))
                .satisfiesExactly(
                        message -> assertThat(message).isEqualTo(new ServerMsg.Left(0)),
                        message -> assertThat(message).isInstanceOf(ServerMsg.GameMoveState.class),
                        message -> assertThat(message).isInstanceOf(ServerMsg.GameResult.class));
    }

    @Test
    @DisplayName("시작 직전에 퇴장 요청이 들어온 참가자는 경기 명단에서 제외한다")
    void excludesPlayerLeavingBeforeStart() {
        // given
        List<ServerMsg> responses = connect(100);
        join(100, "모카", 0);
        connect(200);
        join(200, "구름", 1);
        connect(300);
        join(300, "별", 2);
        ready(300, true);
        responses.clear();
        sessionManager.leave(200);
        sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);
        long loadingId = responses.stream()
                .filter(ServerMsg.LoadGame.class::isInstance)
                .map(ServerMsg.LoadGame.class::cast)
                .findFirst()
                .orElseThrow()
                .loadingId();
        completeLoading(100, loadingId);
        completeLoading(300, loadingId);

        // then
        assertThat(responses)
                .filteredOn(ServerMsg.Start.class::isInstance)
                .containsExactly(new ServerMsg.Start(
                        List.of(new GamePlayerInfo(0, "모카", 0, 1.5, 1.5), new GamePlayerInfo(2, "별", 2, 3.5, 3.5))));
    }

    @Test
    @DisplayName("시작 직전 퇴장으로 한 명만 남으면 경기를 시작하지 않는다")
    void preventsStartWhenDepartureLeavesOnePlayer() {
        // given
        List<ServerMsg> remaining = connect(100);
        join(100, "모카", 0);
        connect(200);
        join(200, "구름", 1);
        leave(200);
        remaining.clear();
        sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(remaining).isEmpty();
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
