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

class LobbyTest {
    private final Lobby lobby = new Lobby();
    private final ClientMsg.Join first = new ClientMsg.Join("모카", 0);
    private final ClientMsg.Join second = new ClientMsg.Join("구름", 1);

    @Test
    @DisplayName("입장자는 WELCOME, 기존 참가자는 JOINED를 받고 전원이 준비 목록을 받는다")
    void welcomesAndNotifiesInOrder() {
        // given
        PlayerInfo host = new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN);
        PlayerInfo guest = new PlayerInfo(1, "구름", 1, 956, 470, Direction.DOWN);

        // when
        List<Outbound> initial = lobby.join(100, first);
        List<Outbound> joined = lobby.join(200, second);

        // then
        assertThat(initial).startsWith(Outbound.Send.to(100, new ServerMsg.Welcome(0, List.of(host))));
        assertThat(joined)
                .containsExactly(
                        Outbound.Send.to(200, new ServerMsg.Welcome(1, List.of(host, guest))),
                        Outbound.Send.to(100, new ServerMsg.Joined(guest)),
                        new Outbound.Send(List.of(100L, 200L), new ServerMsg.ReadyState(0, List.of(0))));
    }

    @Test
    @DisplayName("퇴장 뒤에는 남은 입장자에게만 LEFT를 보내고 다음 WELCOME에서 퇴장자를 뺀다")
    void removesDepartedPlayer() {
        // given
        lobby.join(100, first);
        lobby.join(200, second);
        lobby.join(300, new ClientMsg.Join("별", 2));

        // when
        List<Outbound> left = lobby.leave(100);
        List<Outbound> ready = lobby.readyState();
        List<Outbound> joined = lobby.join(400, first);

        // then
        assertThat(left).containsExactly(new Outbound.Send(List.of(200L, 300L), new ServerMsg.Left(0)));
        assertThat(ready)
                .containsExactly(new Outbound.Send(List.of(200L, 300L), new ServerMsg.ReadyState(1, List.of(1))));
        assertThat(joined)
                .startsWith(
                        Outbound.Send.to(
                                400,
                                new ServerMsg.Welcome(
                                        0, List.of(lobby.player(200), lobby.player(300), lobby.player(400)))),
                        new Outbound.Send(List.of(200L, 300L), new ServerMsg.Joined(lobby.player(400))));
    }

    @Test
    @DisplayName("입장 전이거나 이미 나간 세션의 퇴장은 무시한다")
    void ignoresUnknownLeaves() {
        // given
        lobby.join(100, first);
        lobby.join(200, second);
        lobby.leave(200);

        // when
        List<Outbound> repeated = lobby.leave(200);
        List<Outbound> unknown = lobby.leave(300);

        // then
        assertThat(repeated).isEmpty();
        assertThat(unknown).isEmpty();
    }

    @Test
    @DisplayName("중복 이름으로 거절된 세션에는 REJECT만 보낸다")
    void rejectsOnlyApplicant() {
        // given
        lobby.join(100, first);

        // when
        List<Outbound> rejected = lobby.join(200, first);

        // then
        assertThat(rejected).containsExactly(new Outbound.Reject(200, RejectReason.NAME_TAKEN));
        assertThat(lobby.sessionIds()).containsExactly(100L);
    }

    @Test
    @DisplayName("준비 상태가 바뀐 경우만 전원에게 알린다")
    void sendsReadyChanges() {
        // given
        lobby.join(100, first);
        lobby.join(200, second);

        // when
        List<Outbound> ready = lobby.changeReady(200, true);

        // then
        assertThat(ready)
                .containsExactly(new Outbound.Send(List.of(100L, 200L), new ServerMsg.ReadyState(0, List.of(0, 1))));
        assertThat(lobby.changeReady(200, true)).isEmpty();
        assertThat(lobby.changeReady(100, false)).isEmpty();
    }

    @Test
    @DisplayName("큰 세션 ID도 본인을 빼고 마지막 이동만 한 번 알린다")
    void sendsLastMoveToOthers() {
        // given
        lobby.join(500, first);
        lobby.join(200, second);
        lobby.move(500, new ClientMsg.Move(829, 463, Direction.LEFT));
        lobby.move(500, new ClientMsg.Move(839, 463, Direction.RIGHT));

        // when
        List<Outbound> moves = lobby.moved();

        // then
        assertThat(moves).containsExactly(Outbound.Send.to(200, new ServerMsg.Moved(0, 839, 463, Direction.RIGHT)));
        assertThat(lobby.moved()).isEmpty();
    }

    @Test
    @DisplayName("풀숲으로 이동한 뒤 지도 밖 이동을 요청하면 마지막 승인 좌표를 보낸다")
    void sendsLastValidMove() {
        // given
        lobby.join(100, first);
        lobby.join(200, second);
        lobby.move(100, new ClientMsg.Move(836, 840, Direction.DOWN));

        // when
        lobby.move(100, new ClientMsg.Move(-500, 50_000, Direction.DOWN));

        // then
        assertThat(lobby.moved())
                .containsExactly(Outbound.Send.to(200, new ServerMsg.Moved(0, 836, 840, Direction.DOWN)));
    }
}
