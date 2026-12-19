package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherReadyStateTest {
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("입장하면 새 참가자를 포함한 입장자 전원이 방장과 준비 목록을 READY_STATE로 받는다")
    void sendsReadyStateToAllOnJoin() {
        // given
        List<ServerMsg> host = connect(100);
        join(100, "모카", 0);
        host.clear();
        List<ServerMsg> newcomer = connect(200);

        // when
        join(200, "구름", 1);

        // then
        ServerMsg.ReadyState expected = new ServerMsg.ReadyState(0, List.of(0));
        assertThat(host)
                .containsExactly(new ServerMsg.Joined(new PlayerInfo(1, "구름", 1, 956, 470, Direction.DOWN)), expected);
        assertThat(newcomer).last().isEqualTo(expected);
    }

    @Test
    @DisplayName("참가자가 준비하면 입장자 전원이 그 참가자가 들어간 준비 목록을 받는다")
    void sendsReadyStateWhenGuestReady() {
        // given
        List<ServerMsg> host = connect(100);
        join(100, "모카", 0);
        List<ServerMsg> guest = connect(200);
        join(200, "구름", 1);
        host.clear();
        guest.clear();

        // when
        ready(200, true);

        // then
        ServerMsg.ReadyState expected = new ServerMsg.ReadyState(0, List.of(0, 1));
        assertThat(host).containsExactly(expected);
        assertThat(guest).containsExactly(expected);
    }

    @Test
    @DisplayName("준비 상태가 바뀌지 않는 READY에는 READY_STATE를 보내지 않는다")
    void ignoresUnchangedReady() {
        // given
        List<ServerMsg> host = connect(100);
        join(100, "모카", 0);
        connect(200);
        join(200, "구름", 1);
        ready(200, true);
        host.clear();

        // when
        ready(200, true);
        ready(100, false);

        // then
        assertThat(host).isEmpty();
    }

    @Test
    @DisplayName("방장이 나가면 남은 입장자는 다음 입장자를 방장으로 하는 READY_STATE를 받는다")
    void sendsNewHostOnHostLeave() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> guest = connect(200);
        join(200, "구름", 1);
        guest.clear();

        // when
        leave(100);

        // then
        assertThat(guest).containsExactly(new ServerMsg.Left(0), new ServerMsg.ReadyState(1, List.of(1)));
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
}
