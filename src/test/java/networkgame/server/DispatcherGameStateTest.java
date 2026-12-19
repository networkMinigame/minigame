package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherGameStateTest {
    private static final long TIMEOUT_TICK = 10_000;
    private static final long STATE_INTERVAL_MILLIS = 33;

    @AutoClose
    private final DispatcherFixture fixture = new DispatcherFixture();

    @Test
    @DisplayName("JOIN하지 않은 연결에는 경기 이동 상태를 보내지 않는다")
    void excludesUnjoinedConnection() {
        // given
        List<ServerMsg> unjoined = fixture.connect(900);
        fixture.startGameAtZero(100, 200);

        // when
        fixture.loop.tick(STATE_INTERVAL_MILLIS);

        // then
        assertThat(fixture.messages(100)).anyMatch(ServerMsg.GameMoveState.class::isInstance);
        assertThat(unjoined).isEmpty();
    }

    @Test
    @DisplayName("응답 시간이 초과된 참가자를 이동 상태에서 제외한다")
    void excludesTimedOutPlayerFromMoves() {
        // given
        prepareTimeout();

        // when
        fixture.loop.tick(TIMEOUT_TICK);

        // then
        assertThat(fixture.messages(100))
                .filteredOn(ServerMsg.GameMoveState.class::isInstance)
                .map(ServerMsg.GameMoveState.class::cast)
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
        assertThat(fixture.messages(200)).noneMatch(ServerMsg.GameMoveState.class::isInstance);
    }

    @Test
    @DisplayName("응답 시간이 초과된 참가자를 강아지 상태 수신자에서 제외한다")
    void excludesTimedOutPlayerFromDogWaves() {
        // given
        prepareTimeout();

        // when
        fixture.loop.tick(TIMEOUT_TICK);

        // then
        assertThat(fixture.messages(200)).noneMatch(ServerMsg.DogWaveState.class::isInstance);
        assertThat(fixture.messages(100)).anyMatch(ServerMsg.DogWaveState.class::isInstance);
    }

    private void prepareTimeout() {
        fixture.startGameAtZero(100, 200, 300);
        fixture.sessions.receive(100, new ClientMsg.Pong(0));
        fixture.sessions.receive(300, new ClientMsg.Pong(0));
        fixture.loop.tick(TIMEOUT_TICK - 1_000);
        fixture.messages(100).clear();
        fixture.messages(200).clear();
    }
}
