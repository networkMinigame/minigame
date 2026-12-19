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
    private final DispatcherFixture dispatcherFixture = new DispatcherFixture();

    @Test
    @DisplayName("JOIN하지 않은 연결에는 경기 이동 상태를 보내지 않는다")
    void excludesUnjoinedConnection() {
        // given
        List<ServerMsg> unjoined = dispatcherFixture.connect(900);
        dispatcherFixture.startGameAtZero(100, 200);

        // when
        dispatcherFixture.dispatcherLoop.tick(STATE_INTERVAL_MILLIS);

        // then
        assertThat(dispatcherFixture.messages(100)).anyMatch(ServerMsg.GameMoveState.class::isInstance);
        assertThat(unjoined).isEmpty();
    }

    @Test
    @DisplayName("응답 시간이 초과된 참가자를 이동 상태에서 제외한다")
    void excludesTimedOutPlayerFromMoves() {
        // given
        prepareTimeout();

        // when
        dispatcherFixture.dispatcherLoop.tick(TIMEOUT_TICK);

        // then
        assertThat(dispatcherFixture.messages(100))
                .filteredOn(ServerMsg.GameMoveState.class::isInstance)
                .map(ServerMsg.GameMoveState.class::cast)
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
        assertThat(dispatcherFixture.messages(200)).noneMatch(ServerMsg.GameMoveState.class::isInstance);
    }

    @Test
    @DisplayName("응답 시간이 초과된 참가자를 강아지 상태 수신자에서 제외한다")
    void excludesTimedOutPlayerFromDogWaves() {
        // given
        prepareTimeout();

        // when
        dispatcherFixture.dispatcherLoop.tick(TIMEOUT_TICK);

        // then
        assertThat(dispatcherFixture.messages(200)).noneMatch(ServerMsg.DogWaveState.class::isInstance);
        assertThat(dispatcherFixture.messages(100)).anyMatch(ServerMsg.DogWaveState.class::isInstance);
    }

    private void prepareTimeout() {
        dispatcherFixture.startGameAtZero(100, 200, 300);
        dispatcherFixture.sessionManager.receive(100, new ClientMsg.Pong(0));
        dispatcherFixture.sessionManager.receive(300, new ClientMsg.Pong(0));
        dispatcherFixture.dispatcherLoop.tick(TIMEOUT_TICK - 1_000);
        dispatcherFixture.messages(100).clear();
        dispatcherFixture.messages(200).clear();
    }
}
