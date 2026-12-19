package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherResultTest {
    private static final long EXPECTED_RESULT_DISPLAY_MILLIS = 5_000;
    private static final long RESULT_TICK_MILLIS = 33;
    private static final long RESULT_DISPLAY_END_AFTER_DEPARTURE = RESULT_TICK_MILLIS + EXPECTED_RESULT_DISPLAY_MILLIS;

    @AutoClose
    private final DispatcherFixture fixture = new DispatcherFixture();

    @Test
    @DisplayName("같은 주기에 전원이 퇴장하면 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenEveryoneLeavesInOneTick() {
        // given
        fixture.startGameAtZero(100, 200);
        fixture.sessions.leave(100);
        fixture.sessions.leave(200);
        fixture.loop.tick(RESULT_TICK_MILLIS);

        // when
        List<ServerMsg> received = joinNewPlayer(RESULT_TICK_MILLIS + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    @Test
    @DisplayName("결과 단계에서 마지막 참가자가 나가도 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenWinnerLeavesResultPhase() {
        // given
        fixture.startGameAtZero(100, 200);
        fixture.sessions.leave(200);
        fixture.loop.tick(RESULT_TICK_MILLIS);

        fixture.sessions.leave(100);
        fixture.loop.tick(2 * RESULT_TICK_MILLIS);

        // when
        List<ServerMsg> received = joinNewPlayer(2 * RESULT_TICK_MILLIS + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    @Test
    @DisplayName("연결이 남은 참가자에게만 결과를 전송한다")
    void sendsFinalResultOnlyToConnectedParticipant() {
        // given
        List<ServerMsg> unjoined = fixture.connect(900);
        fixture.startGameAtZero(100, 200, 300);
        fixture.sessions.leave(200);
        fixture.sessions.leave(300);

        // when
        fixture.loop.tick(RESULT_TICK_MILLIS);

        // then
        assertThat(fixture.messages(100)).anyMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(fixture.messages(200)).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(fixture.messages(300)).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(unjoined).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("결과 뒤 로비에 복귀하면 명단 다음에 준비 상태를 보낸다")
    void announcesRosterBeforeReadyState() {
        // given
        List<ServerMsg> remaining = finishDodgeAfterGuestLeaves();

        // when
        fixture.loop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // then
        assertThat(remaining)
                .startsWith(
                        new ServerMsg.LobbyReturned(List.of(new PlayerInfo(0, "참가자0", 0, 836, 470, Direction.DOWN))),
                        new ServerMsg.ReadyState(0, List.of(0)));
    }

    @Test
    @DisplayName("결과 뒤 로비로 복귀하면 새 참가자가 입장할 수 있다")
    void acceptsNewPlayerAfterReturningToLobby() {
        // given
        finishDodgeAfterGuestLeaves();
        fixture.loop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // when
        List<ServerMsg> received = joinNewPlayer(RESULT_DISPLAY_END_AFTER_DEPARTURE + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    private List<ServerMsg> joinNewPlayer(long nowMillis) {
        List<ServerMsg> newPlayer = fixture.connect(900);
        fixture.sessions.receive(900, new ClientMsg.Join("새참가자", 0));
        fixture.loop.tick(nowMillis);
        return newPlayer;
    }

    private List<ServerMsg> finishDodgeAfterGuestLeaves() {
        fixture.startGameAtZero(100, 200);
        fixture.sessions.leave(200);
        fixture.loop.tick(RESULT_TICK_MILLIS);
        List<ServerMsg> remaining = fixture.messages(100);
        remaining.clear();
        return remaining;
    }
}
