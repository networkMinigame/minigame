package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SessionManagerTest {
    @Test
    @DisplayName("한 연결의 종료가 실패해도 다른 연결에 종료를 요청한다")
    void closesRemainingConnectionsAfterFailure() {
        // given
        SessionManager sessionManager = new SessionManager();
        List<Long> attempted = new ArrayList<>();
        sessionManager.register(0, new Session(new Socket(), 0L, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                attempted.add(0L);
                throw new IllegalStateException("종료 실패 테스트");
            }
        });
        sessionManager.register(1, new Session(new Socket(), 0L, sessionManager) {
            @Override
            public void send(ServerMsg message) {}

            @Override
            public void close() {
                attempted.add(1L);
            }
        });

        // when
        boolean success = sessionManager.closeAll();

        // then
        assertThat(success).isFalse();
        assertThat(attempted).containsExactlyInAnyOrder(0L, 1L);
    }
}
