package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.game.MatchRunner;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherContinueTest {
    private static final long HOST = 100;
    private static final long GUEST = 200;
    private static final long DEPARTED = 300;
    private static final long TRAIN_END = 10_000;
    private static final long POLL_START = TRAIN_END + 5_000;

    @AutoClose
    private final DispatcherFixture fixture = new DispatcherFixture(FixedIndexRandom.pickingTrain());

    @Test
    @DisplayName("경기 중 응답이 끊긴 세션을 기록하고 남은 참가자에게 퇴장과 결과를 순서대로 알린다")
    void recordsTimeoutBeforeResult() {
        // given
        fixture.startGameAtZero(HOST, GUEST, DEPARTED);
        fixture.sessions.receive(HOST, new ClientMsg.Pong(0));
        fixture.sessions.receive(GUEST, new ClientMsg.Pong(0));
        try (var log = new LogCapture(MatchRunner.class, Level.INFO)) {
            // when
            fixture.loop.tick(TRAIN_END);

            // then
            assertThat(log.events())
                    .anyMatch(event -> event.getFormattedMessage().contains("phase=PLAYING sessionId=300"));
            assertThat(fixture.isClosed(DEPARTED)).isTrue();
            for (long id : List.of(HOST, GUEST)) {
                assertThat(fixture.messages(id))
                        .filteredOn(msg -> msg instanceof ServerMsg.Left || msg instanceof ServerMsg.GameResult)
                        .hasExactlyElementsOfTypes(ServerMsg.Left.class, ServerMsg.GameResult.class);
            }
        }
    }

    @Test
    @DisplayName("로비 준비 요청은 표로 세지 않고 남은 두 세션의 동의를 받은 뒤에만 다음 경기를 로딩한다")
    void requiresVotesFromBothSessions() {
        // given
        openPoll();
        fixture.sessions.receive(HOST, new ClientMsg.ContinueVote(1, true));
        fixture.sessions.receive(GUEST, new ClientMsg.Ready(true));
        fixture.loop.tick(POLL_START + 1);
        assertThat(fixture.messages(HOST)).noneMatch(ServerMsg.LoadGame.class::isInstance);

        // when
        fixture.sessions.receive(GUEST, new ClientMsg.ContinueVote(1, true));
        fixture.loop.tick(POLL_START + 2);

        // then
        for (long id : List.of(HOST, GUEST)) {
            assertThat(fixture.messages(id)).containsExactly(new ServerMsg.LoadGame(2, MiniGameType.DODGE));
        }
    }

    @Test
    @DisplayName("거절하면 로비 명단 뒤에 방장만 준비된 상태를 보내고 개인별 응답은 전송하지 않는다")
    void restoresReadyStateOnDecline() {
        // given
        openPoll();

        // when
        fixture.sessions.receive(GUEST, new ClientMsg.ContinueVote(1, false));
        fixture.loop.tick(POLL_START + 1);

        // then
        for (long id : List.of(HOST, GUEST)) {
            assertThat(fixture.messages(id))
                    .hasExactlyElementsOfTypes(ServerMsg.LobbyReturned.class, ServerMsg.ReadyState.class);
            assertThat(fixture.messages(id).getLast()).isEqualTo(new ServerMsg.ReadyState(0, List.of(0)));
        }
    }

    private void openPoll() {
        fixture.startGameAtZero(HOST, GUEST, DEPARTED);
        fixture.sessions.leave(DEPARTED);
        fixture.sessions.receive(HOST, new ClientMsg.Pong(0));
        fixture.sessions.receive(GUEST, new ClientMsg.Pong(0));
        fixture.loop.tick(TRAIN_END);
        fixture.loop.tick(POLL_START);
        for (long id : List.of(HOST, GUEST)) {
            assertThat(fixture.messages(id)).containsOnlyOnce(new ServerMsg.ContinueRequest(1, 15));
            fixture.messages(id).clear();
        }
    }
}
