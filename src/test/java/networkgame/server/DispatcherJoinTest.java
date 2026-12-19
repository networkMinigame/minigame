package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherJoinTest {

    @AutoClose
    private final DispatcherFixture dispatcherFixture = new DispatcherFixture();

    @Test
    @DisplayName("입장 전 연결에는 다른 참가자의 퇴장 알림을 보내지 않는다")
    void skipsUnjoinedConnectionWhenNotifyingLeave() {
        // given
        dispatcherFixture.join(100, "모카", 0);
        List<ServerMsg> pending = dispatcherFixture.connect(200);

        // when
        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(pending).isEmpty();
    }

    @Test
    @DisplayName("같은 tick에 퇴장 다음으로 입장한 참가자는 앞선 퇴장 알림을 받지 않는다")
    void skipsNewcomerJoinedAfterLeaveInSameTick() {
        // given
        dispatcherFixture.join(100, "모카", 0);
        List<ServerMsg> remaining = dispatcherFixture.join(200, "구름", 1);
        List<ServerMsg> newcomer = dispatcherFixture.connect(300);

        // when
        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.sessionManager.receive(300, new ClientMsg.Join("보리", 2));
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(remaining).contains(new ServerMsg.Left(0));
        assertThat(newcomer).doesNotContain(new ServerMsg.Left(0));
    }

    @Test
    @DisplayName("입장 거절 뒤 같은 연결에서 대기 중인 JOIN은 무시한다")
    void ignoresQueuedJoinAfterRejection() {
        // given
        dispatcherFixture.join(100, "모카", 0);
        List<ServerMsg> responses = dispatcherFixture.connect(500);
        dispatcherFixture.sessionManager.receive(500, new ClientMsg.Join("모카", 0));
        dispatcherFixture.sessionManager.receive(500, new ClientMsg.Join("구름", 1));

        // when
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(responses).containsExactly(new ServerMsg.Reject(RejectReason.NAME_TAKEN));
    }

    @Test
    @DisplayName("경기 시작 후 퇴장해 빈자리가 생겨도 신규 입장은 거절한다")
    void continuesAfterStartAndLeave() {
        // given
        dispatcherFixture.startGameAtZero(300, 100);
        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.dispatcherLoop.tick(1);
        List<ServerMsg> newcomer = dispatcherFixture.connect(200);

        // when
        dispatcherFixture.sessionManager.receive(200, new ClientMsg.Join("구름", 1));
        dispatcherFixture.dispatcherLoop.tick(2);

        // then
        assertThat(newcomer).containsExactly(new ServerMsg.Reject(RejectReason.GAME_STARTED));
    }
}
