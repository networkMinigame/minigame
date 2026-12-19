package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.PlayerInfo;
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
    @DisplayName("첫 참가자는 자기 정보만 담긴 WELCOME을 받는다")
    void sendsWelcomeToFirstPlayer() {
        // given
        List<ServerMsg> first = connect(100);

        // when
        join(100, "모카", 2);

        // then
        assertThat(withoutReadyState(first))
                .singleElement()
                .isInstanceOfSatisfying(ServerMsg.Welcome.class, welcome -> {
                    assertThat(welcome.id()).isZero();
                    assertThat(welcome.players()).singleElement().satisfies(player -> {
                        assertThat(player.id()).isEqualTo(welcome.id());
                        assertThat(player.name()).isEqualTo("모카");
                        assertThat(player.character()).isZero();
                    });
                });
    }

    @Test
    @DisplayName("두 번째 참가자는 두 명의 입장자 목록을 WELCOME으로 받는다")
    void sendsWelcomeToSecondPlayer() {
        // given
        connect(0);
        join(0, "모카", 0);
        List<ServerMsg> newcomer = connect(1);

        // when
        join(1, "구름", 1);

        // then
        assertThat(withoutReadyState(newcomer))
                .singleElement()
                .isInstanceOfSatisfying(ServerMsg.Welcome.class, welcome -> {
                    assertThat(welcome.id()).isEqualTo(1);
                    assertThat(welcome.players()).extracting(PlayerInfo::name).containsExactly("모카", "구름");
                });
    }

    @Test
    @DisplayName("기존 참가자는 새 참가자의 정보를 JOINED로 받는다")
    void notifiesExistingPlayerOfJoin() {
        // given
        List<ServerMsg> existing = connect(0);
        join(0, "모카", 0);
        existing.clear();
        connect(1);

        // when
        join(1, "구름", 1);

        // then
        assertThat(withoutReadyState(existing))
                .singleElement()
                .isInstanceOfSatisfying(ServerMsg.Joined.class, joined -> {
                    assertThat(joined.player().id()).isEqualTo(1);
                    assertThat(joined.player().name()).isEqualTo("구름");
                    assertThat(joined.player().character()).isEqualTo(1);
                });
    }

    @Test
    @DisplayName("퇴장한 참가자는 다음 WELCOME의 입장자 목록에서 빠진다")
    void removesDepartedPlayerFromRoster() {
        // given
        connect(0);
        join(0, "모카", 0);
        connect(1);
        join(1, "구름", 1);
        leave(0);
        List<ServerMsg> newcomer = connect(2);

        // when
        join(2, "별", 2);

        // then
        assertThat(withoutReadyState(newcomer))
                .singleElement()
                .isInstanceOfSatisfying(
                        ServerMsg.Welcome.class,
                        welcome -> assertThat(welcome.players())
                                .extracting(PlayerInfo::name)
                                .containsExactly("구름", "별"));
    }

    @Test
    @DisplayName("퇴장한 연결에는 이후 입장 알림을 보내지 않는다")
    void skipsDepartedConnectionWhenNotifyingJoin() {
        // given
        List<ServerMsg> departed = connect(0);
        join(0, "모카", 0);
        departed.clear();
        leave(0);
        connect(1);

        // when
        join(1, "구름", 1);

        // then
        assertThat(departed).isEmpty();
    }

    @Test
    @DisplayName("퇴장으로 비워진 ID를 새 참가자에게 배정한다")
    void reusesDepartedPlayerId() {
        // given
        connect(0);
        join(0, "모카", 0);
        connect(1);
        join(1, "구름", 1);
        leave(0);
        List<ServerMsg> newcomer = connect(2);

        // when
        join(2, "별", 2);

        // then
        assertThat(withoutReadyState(newcomer))
                .singleElement()
                .isInstanceOfSatisfying(
                        ServerMsg.Welcome.class,
                        welcome -> assertThat(welcome.id()).isZero());
    }

    @Test
    @DisplayName("남은 참가자 모두에게 퇴장한 플레이어 ID를 알린다")
    void notifiesRemainingPlayersOfLeave() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> second = connect(200);
        join(200, "구름", 1);
        List<ServerMsg> third = connect(300);
        join(300, "별", 2);
        second.clear();
        third.clear();

        // when
        leave(100);

        // then
        assertThat(withoutReadyState(second)).containsExactly(new ServerMsg.Left(0));
        assertThat(withoutReadyState(third)).containsExactly(new ServerMsg.Left(0));
    }

    @Test
    @DisplayName("이미 퇴장한 연결의 종료에는 알림을 다시 보내지 않는다")
    void ignoresRepeatedLeave() {
        // given
        connect(100);
        join(100, "모카", 0);
        List<ServerMsg> remaining = connect(200);
        join(200, "구름", 1);
        leave(100);
        remaining.clear();

        // when
        leave(100);

        // then
        assertThat(remaining).isEmpty();
    }

    @Test
    @DisplayName("입장하지 않은 연결이 끊겨도 퇴장 알림을 보내지 않는다")
    void ignoresLeaveBeforeJoin() {
        // given
        List<ServerMsg> remaining = connect(100);
        join(100, "모카", 0);
        connect(200);
        remaining.clear();

        // when
        leave(200);

        // then
        assertThat(remaining).isEmpty();
    }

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
    @DisplayName("퇴장한 연결에는 자신의 퇴장 알림을 보내지 않는다")
    void skipsDepartedConnectionWhenNotifyingLeave() {
        // given
        List<ServerMsg> departed = connect(100);
        join(100, "모카", 0);
        departed.clear();

        // when
        leave(100);

        // then
        assertThat(departed).isEmpty();
    }

    @Test
    @DisplayName("다섯 번째 참가자는 정원 초과로 거절된다")
    void rejectsFifth() {
        // given
        for (int id = 0; id < 4; id++) {
            connect(id);
            join(id, "참가자" + id, 0);
        }
        List<ServerMsg> responses = connect(500);

        // when
        join(500, "새참가자", 0);

        // then
        assertThat(responses).containsExactly(new ServerMsg.Reject(RejectReason.FULL));
    }

    @Test
    @DisplayName("같은 이름의 참가자는 이름 중복으로 거절된다")
    void rejectsDuplicateName() {
        // given
        connect(0);
        join(0, "모카", 0);
        List<ServerMsg> responses = connect(500);

        // when
        join(500, "모카", 0);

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
