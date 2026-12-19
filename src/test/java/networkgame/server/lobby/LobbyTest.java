package networkgame.server.lobby;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LobbyTest {
    private final Lobby lobby = new Lobby();
    private final ClientMsg.Join firstJoin = new ClientMsg.Join("모카", 0);
    private final ClientMsg.Join secondJoin = new ClientMsg.Join("구름", 1);

    private void joinHostAndGuest() {
        lobby.join(100, firstJoin);
        lobby.join(200, secondJoin);
    }

    @Test
    @DisplayName("첫 입장자는 자신의 정보를 WELCOME으로 받는다")
    void welcomesFirstPlayer() {
        // given
        PlayerInfo host = new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN);

        // when
        List<Outbound> initial = lobby.join(100, firstJoin);

        // then
        assertThat(initial).startsWith(Outbound.Send.to(100, new ServerMsg.Welcome(0, List.of(host))));
    }

    @Test
    @DisplayName("두 번째 입장 때 WELCOME, JOINED, READY_STATE의 대상과 순서를 정한다")
    void notifiesOnGuestJoin() {
        // given
        lobby.join(100, firstJoin);
        PlayerInfo guest = new PlayerInfo(1, "구름", 1, 956, 470, Direction.DOWN);

        // when
        List<Outbound> joined = lobby.join(200, secondJoin);

        // then
        assertThat(joined)
                .containsExactly(
                        Outbound.Send.to(200, new ServerMsg.Welcome(1, List.of(lobby.player(100), guest))),
                        Outbound.Send.to(100, new ServerMsg.Joined(guest)),
                        new Outbound.Send(List.of(100L, 200L), new ServerMsg.ReadyState(0, List.of(0))));
    }

    @Test
    @DisplayName("퇴장자 본인을 제외한 입장자에게 LEFT를 보낸다")
    void notifiesRemainingPlayers() {
        // given
        joinHostAndGuest();
        lobby.join(300, new ClientMsg.Join("별", 2));

        // when
        List<Outbound> left = lobby.leave(100);

        // then
        assertThat(left).containsExactly(new Outbound.Send(List.of(200L, 300L), new ServerMsg.Left(0)));
    }

    @Test
    @DisplayName("방장이 나가면 다음 참가자를 방장으로 알린다")
    void reportsNewHost() {
        // given
        joinHostAndGuest();
        lobby.leave(100);

        // when
        List<Outbound> ready = lobby.readyState();

        // then
        assertThat(ready).containsExactly(Outbound.Send.to(200, new ServerMsg.ReadyState(1, List.of(1))));
    }

    @Test
    @DisplayName("퇴장 후 새 입장자에게 남은 명단과 다시 배정한 ID를 알린다")
    void welcomesAfterDeparture() {
        // given
        joinHostAndGuest();
        lobby.leave(100);
        ClientMsg.Join newcomer = new ClientMsg.Join("보리", 0);

        // when
        List<Outbound> joined = lobby.join(400, newcomer);

        // then
        assertThat(joined)
                .startsWith(
                        Outbound.Send.to(400, new ServerMsg.Welcome(0, List.of(lobby.player(200), lobby.player(400)))),
                        Outbound.Send.to(200, new ServerMsg.Joined(lobby.player(400))));
    }

    @ParameterizedTest
    @ValueSource(longs = {200, 300})
    @DisplayName("입장 전이거나 이미 나간 세션의 퇴장은 무시한다")
    void ignoresUnknownLeaves(long sessionId) {
        // given
        joinHostAndGuest();
        lobby.leave(200);

        // when
        List<Outbound> messages = lobby.leave(sessionId);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("중복 이름으로 거절된 세션에는 REJECT만 보낸다")
    void rejectsOnlyApplicant() {
        // given
        lobby.join(100, firstJoin);

        // when
        List<Outbound> rejected = lobby.join(200, firstJoin);

        // then
        assertThat(rejected).containsExactly(new Outbound.Reject(200, RejectReason.NAME_TAKEN));
        assertThat(lobby.sessionIds()).containsExactly(100L);
    }

    @Test
    @DisplayName("준비 상태가 바뀐 경우만 전원에게 알린다")
    void sendsReadyChanges() {
        // given
        joinHostAndGuest();

        // when
        List<Outbound> ready = lobby.changeReady(200, true);

        // then
        assertThat(ready)
                .containsExactly(new Outbound.Send(List.of(100L, 200L), new ServerMsg.ReadyState(0, List.of(0, 1))));
    }

    @Test
    @DisplayName("같은 준비 요청을 다시 보내도 알림을 반복하지 않는다")
    void ignoresRepeatedReady() {
        // given
        joinHostAndGuest();
        lobby.changeReady(200, true);

        // when
        List<Outbound> messages = lobby.changeReady(200, true);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("입장하지 않은 세션의 준비 요청에는 알림을 보내지 않는다")
    void ignoresReadyFromUnjoinedSession() {
        // given
        joinHostAndGuest();

        // when
        List<Outbound> messages = lobby.changeReady(300, true);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("방장의 준비 취소 요청에는 알림을 보내지 않는다")
    void ignoresHostReadyChange() {
        // given
        joinHostAndGuest();

        // when
        List<Outbound> messages = lobby.changeReady(100, false);

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("큰 세션 ID도 본인을 빼고 마지막 이동만 한 번 알린다")
    void sendsLastMoveToOthers() {
        // given
        lobby.join(500, firstJoin);
        lobby.join(200, secondJoin);
        lobby.move(500, new ClientMsg.Move(829, 463, Direction.LEFT));
        lobby.move(500, new ClientMsg.Move(839, 463, Direction.RIGHT));

        // when
        List<Outbound> notifications = lobby.takeMovementNotifications();

        // then
        assertThat(notifications)
                .containsExactly(Outbound.Send.to(200, new ServerMsg.Moved(0, 839, 463, Direction.RIGHT)));
    }

    @Test
    @DisplayName("이미 알린 이동은 다음 주기에 다시 알리지 않는다")
    void clearsReportedMoves() {
        // given
        joinHostAndGuest();
        lobby.move(100, new ClientMsg.Move(829, 463, Direction.LEFT));
        lobby.takeMovementNotifications();

        // when
        List<Outbound> messages = lobby.takeMovementNotifications();

        // then
        assertThat(messages).isEmpty();
    }

    @Test
    @DisplayName("풀숲으로 이동한 뒤 지도 밖 이동을 요청하면 마지막 승인 좌표를 보낸다")
    void sendsLastValidMove() {
        // given
        joinHostAndGuest();
        lobby.move(100, new ClientMsg.Move(836, 840, Direction.DOWN));

        lobby.move(100, new ClientMsg.Move(-500, 50_000, Direction.DOWN));

        // when
        List<Outbound> messages = lobby.takeMovementNotifications();

        // then
        assertThat(messages).containsExactly(Outbound.Send.to(200, new ServerMsg.Moved(0, 836, 840, Direction.DOWN)));
    }

    @ParameterizedTest
    @CsvSource({"100, false, false", "100, true, true", "200, true, false", "900, true, false"})
    @DisplayName("전원 준비 후 입장한 방장에게만 시작을 허용한다")
    void checksStartRequest(long requester, boolean guestReady, boolean expected) {
        // given
        joinHostAndGuest();
        lobby.changeReady(200, guestReady);

        // when
        boolean allowed = lobby.canRequestStart(requester);

        // then
        assertThat(allowed).isEqualTo(expected);
    }
}
