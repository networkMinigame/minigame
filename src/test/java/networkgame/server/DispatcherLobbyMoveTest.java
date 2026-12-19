package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherLobbyMoveTest {
    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("MOVE를 받은 tick에 다른 입장자에게만 MOVED를 보낸다")
    void broadcastsMovedToOthersOnTick() {
        // given
        List<ServerMsg> mover = connect(0);
        join(0, "모카", 0);
        List<ServerMsg> other = connect(1);
        join(1, "구름", 1);
        mover.clear();
        other.clear();

        // when
        move(0, 829, 463, Direction.LEFT);

        // then
        assertThat(other).containsExactly(new ServerMsg.Moved(0, 829, 463, Direction.LEFT));
        assertThat(mover).isEmpty();
    }

    @Test
    @DisplayName("한 tick에 MOVE가 여러 번 오면 마지막 위치만 MOVED로 보낸다")
    void sendsOnlyLatestMovePerTick() {
        // given
        connect(0);
        join(0, "모카", 0);
        List<ServerMsg> other = connect(1);
        join(1, "구름", 1);
        other.clear();
        sessionManager.receive(0, new ClientMsg.Move(829, 463, Direction.LEFT));
        sessionManager.receive(0, new ClientMsg.Move(839, 463, Direction.RIGHT));

        // when
        dispatcherLoop.tick(0);

        // then
        assertThat(other).containsExactly(new ServerMsg.Moved(0, 839, 463, Direction.RIGHT));
    }

    @Test
    @DisplayName("지도 안의 풀숲으로 이동하면 상대에게 도착 위치를 보낸다")
    void broadcastsMoveIntoGrass() {
        // given
        connect(0);
        join(0, "모카", 0);
        List<ServerMsg> other = connect(1);
        join(1, "구름", 1);
        other.clear();

        // when
        move(0, 836, 840, Direction.DOWN);

        // then
        assertThat(other).containsExactly(new ServerMsg.Moved(0, 836, 840, Direction.DOWN));
    }

    @Test
    @DisplayName("지도 밖 좌표를 보내면 MOVED를 보내지 않는다")
    void rejectsMoveOutsideMap() {
        // given
        connect(0);
        join(0, "모카", 0);
        List<ServerMsg> other = connect(1);
        join(1, "구름", 1);
        other.clear();

        // when
        move(0, -500, 50_000, Direction.DOWN);

        // then
        assertThat(other).isEmpty();
    }

    @Test
    @DisplayName("세션 ID가 커도 움직인 본인에게는 MOVED를 보내지 않는다")
    void skipsMoverWithLargeSessionId() {
        // given
        List<ServerMsg> mover = connect(200);
        join(200, "모카", 0);
        connect(300);
        join(300, "구름", 1);
        mover.clear();

        // when
        move(200, 829, 463, Direction.LEFT);

        // then
        assertThat(mover).isEmpty();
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

    private void move(long sessionId, double x, double y, Direction direction) {
        sessionManager.receive(sessionId, new ClientMsg.Move(x, y, direction));
        dispatcherLoop.tick(0);
    }
}
