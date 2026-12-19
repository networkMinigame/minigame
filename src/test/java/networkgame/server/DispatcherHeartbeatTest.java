package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherHeartbeatTest {
    private static final long PING_INTERVAL_MILLIS = 3_000;
    private static final long RESPONSE_TIMEOUT_MILLIS = 10_000;

    @AutoClose
    private final DispatcherFixture fixture = new DispatcherFixture();

    @Test
    @DisplayName("응답 없이 10초가 지나면 연결을 닫는다")
    void closesAtTimeout() {
        // given
        fixture.join(100, "모카", 0);

        // when
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS);

        // then
        assertThat(fixture.isClosed(100)).isTrue();
    }

    @Test
    @DisplayName("타임아웃 퇴장은 LEFT를 한 번만 알린다")
    void notifiesTimeoutOnce() {
        // given
        fixture.join(100, "모카", 0);
        List<ServerMsg> remaining = fixture.join(200, "구름", 1);
        fixture.sessions.receive(200, new ClientMsg.Pong(0));
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS - 1_000);
        remaining.clear();

        // when
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS);
        fixture.sessions.leave(100);
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS + 1);

        // then
        assertThat(remaining)
                .filteredOn(message -> !(message instanceof ServerMsg.ReadyState))
                .containsExactly(new ServerMsg.Left(0));
    }

    @Test
    @DisplayName("한 연결의 종료가 실패해도 다른 시간 초과 연결을 정리한다")
    void continuesAfterCloseFailure() {
        // given
        fixture.join(100, "모카", 0);
        fixture.failOnClose(100);
        fixture.join(200, "구름", 1);
        List<ServerMsg> observer = fixture.join(300, "보리", 2);
        fixture.sessions.receive(300, new ClientMsg.Pong(0));
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS - 1_000);
        observer.clear();

        // when
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS);

        // then
        assertThat(fixture.isClosed(200)).isTrue();
        assertThat(observer)
                .filteredOn(message -> !(message instanceof ServerMsg.ReadyState))
                .containsExactly(new ServerMsg.Left(0), new ServerMsg.Left(1));
    }

    @Test
    @DisplayName("경기 중에도 PING을 보낸다")
    void pingsDuringGame() {
        // given
        fixture.startGameAtZero(300, 100);
        List<ServerMsg> responses = fixture.messages(100);
        responses.clear();

        // when
        fixture.loop.tick(PING_INTERVAL_MILLIS);

        // then
        assertThat(responses).contains(new ServerMsg.Ping(PING_INTERVAL_MILLIS));
    }

    @Test
    @DisplayName("경기 중 PONG을 받은 참가자의 연결을 유지한다")
    void acceptsPongDuringGame() {
        // given
        fixture.startGameAtZero(300, 100);
        fixture.sessions.receive(100, new ClientMsg.Pong(0));
        fixture.loop.tick(PING_INTERVAL_MILLIS);

        // when
        fixture.loop.tick(RESPONSE_TIMEOUT_MILLIS);

        // then
        assertThat(fixture.isClosed(100)).isFalse();
    }
}
