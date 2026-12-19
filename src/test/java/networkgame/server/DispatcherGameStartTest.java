package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherGameStartTest {
    private static final long LOADING_TIMEOUT_MILLIS = LoadingTiming.LOADING_TIMEOUT_MILLIS;

    @AutoClose
    private final DispatcherFixture dispatcherFixture = new DispatcherFixture();

    @Test
    @DisplayName("시작 요청 직전에 승인한 이동은 LOAD_GAME보다 먼저 보낸다")
    void sendsPendingMoveBeforeLoadGame() {
        // given
        List<ServerMsg> first = dispatcherFixture.join(100, "모카", 0);
        dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.ready(200);
        first.clear();
        dispatcherFixture.sessionManager.receive(200, new ClientMsg.Move(100, 200, Direction.DOWN));
        dispatcherFixture.sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(first).hasExactlyElementsOfTypes(ServerMsg.Moved.class, ServerMsg.LoadGame.class);
    }

    @Test
    @DisplayName("로딩 중 참가자가 나가면 남은 입장자에게 LEFT 다음 LOADING_CANCELLED를 보낸다")
    void cancelsLoadingWhenParticipantLeaves() {
        // given
        dispatcherFixture.join(100, "모카", 0);
        List<ServerMsg> remaining = dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.ready(200);
        long loadingId = dispatcherFixture.requestStart(100, 0);
        remaining.clear();

        // when
        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(remaining)
                .containsExactly(
                        new ServerMsg.Left(0),
                        new ServerMsg.LoadingCancelled(loadingId),
                        new ServerMsg.ReadyState(1, List.of(1)));
    }

    @Test
    @DisplayName("로딩 시간 제한 tick에 들어온 마지막 로딩 완료로는 경기를 시작하지 않는다")
    void ignoresLoadCompleteAtTimeout() {
        // given
        List<ServerMsg> first = dispatcherFixture.join(100, "모카", 0);
        List<ServerMsg> second = dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.ready(200);
        long loadingId = dispatcherFixture.requestStart(100, 0);
        dispatcherFixture.completeLoading(loadingId, LoadingTiming.MIN_LOADING_MILLIS, 100);
        dispatcherFixture.sessionManager.receive(100, new ClientMsg.Pong(0));
        dispatcherFixture.sessionManager.receive(200, new ClientMsg.Pong(0));
        dispatcherFixture.dispatcherLoop.tick(LOADING_TIMEOUT_MILLIS - 1_000);
        first.clear();
        second.clear();

        // when
        dispatcherFixture.sessionManager.receive(200, new ClientMsg.LoadComplete(loadingId));
        dispatcherFixture.dispatcherLoop.tick(LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(first)
                .containsExactly(new ServerMsg.LoadingCancelled(loadingId), new ServerMsg.ReadyState(0, List.of(0)));
        assertThat(second)
                .containsExactly(new ServerMsg.LoadingCancelled(loadingId), new ServerMsg.ReadyState(0, List.of(0)));
    }

    @Test
    @DisplayName("경기 시작 후 퇴장한 참가자는 LEFT로 알린다")
    void removesPlayerLeavingAfterStart() {
        // given
        dispatcherFixture.startGameAtZero(100, 200);
        List<ServerMsg> remaining = dispatcherFixture.messages(200);
        remaining.clear();

        // when
        dispatcherFixture.sessionManager.leave(100);
        dispatcherFixture.dispatcherLoop.tick(1);

        // then
        assertThat(remaining)
                .filteredOn(message -> !(message instanceof ServerMsg.ReadyState))
                .satisfiesExactly(
                        message -> assertThat(message).isEqualTo(new ServerMsg.Left(0)),
                        message -> assertThat(message).isInstanceOf(ServerMsg.GameMoveState.class),
                        message -> assertThat(message).isInstanceOf(ServerMsg.GameResult.class));
    }

    @Test
    @DisplayName("시작 직전에 퇴장 요청이 들어온 참가자는 경기 명단에서 제외한다")
    void excludesPlayerLeavingBeforeStart() {
        // given
        List<ServerMsg> responses = dispatcherFixture.join(100, "모카", 0);
        dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.join(300, "별", 2);
        dispatcherFixture.ready(300);
        responses.clear();
        dispatcherFixture.sessionManager.leave(200);
        dispatcherFixture.sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherFixture.dispatcherLoop.tick(0);
        long loadingId = dispatcherFixture.loadingId(100);
        dispatcherFixture.completeLoading(loadingId, LoadingTiming.MIN_LOADING_MILLIS, 100, 300);

        // then
        assertThat(responses)
                .filteredOn(ServerMsg.Start.class::isInstance)
                .containsExactly(new ServerMsg.Start(
                        List.of(new GamePlayerInfo(0, "모카", 0, 1.5, 1.5), new GamePlayerInfo(2, "별", 2, 3.5, 3.5))));
    }

    @Test
    @DisplayName("시작 직전 퇴장으로 한 명만 남으면 경기를 시작하지 않는다")
    void preventsStartWhenDepartureLeavesOnePlayer() {
        // given
        List<ServerMsg> remaining = dispatcherFixture.join(100, "모카", 0);
        dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.sessionManager.leave(200);
        dispatcherFixture.dispatcherLoop.tick(0);
        remaining.clear();
        dispatcherFixture.sessionManager.receive(100, new ClientMsg.StartRequest());

        // when
        dispatcherFixture.dispatcherLoop.tick(0);

        // then
        assertThat(remaining).isEmpty();
    }

    @Test
    @DisplayName("로딩이 취소되면 방장을 뺀 참가자의 준비를 풀고 READY_STATE로 알린다")
    void resetsReadyWhenLoadingCancelled() {
        // given
        List<ServerMsg> host = dispatcherFixture.join(100, "모카", 0);
        dispatcherFixture.join(200, "구름", 1);
        dispatcherFixture.ready(200);
        long loadingId = dispatcherFixture.requestStart(100, 0);
        dispatcherFixture.sessionManager.receive(100, new ClientMsg.Pong(0));
        dispatcherFixture.sessionManager.receive(200, new ClientMsg.Pong(0));
        dispatcherFixture.dispatcherLoop.tick(LOADING_TIMEOUT_MILLIS - 1_000);
        host.clear();

        // when
        dispatcherFixture.dispatcherLoop.tick(LOADING_TIMEOUT_MILLIS);

        // then
        assertThat(host)
                .containsExactly(new ServerMsg.LoadingCancelled(loadingId), new ServerMsg.ReadyState(0, List.of(0)));
    }
}
