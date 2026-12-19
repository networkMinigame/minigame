package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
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
    private static final long RESULT_END = TRAIN_END + 5_000;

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
    @DisplayName("한 명이 나간 뒤 두 명이 남으면 결과 표시가 끝나자마자 두 명으로 다음 경기를 시작한다")
    void automaticallyContinuesWithTwoPlayers() {
        // given
        finishTrainAfterDeparture();

        // when
        fixture.loop.tick(RESULT_END);

        // then
        for (long id : List.of(HOST, GUEST)) {
            assertThat(fixture.messages(id)).containsOnlyOnce(new ServerMsg.LoadGame(2, MiniGameType.DODGE));
        }
        fixture.completeLoading(2, RESULT_END + LoadingTiming.MIN_LOADING_MILLIS, HOST, GUEST);
        assertThat(fixture.firstMessage(HOST, ServerMsg.Start.class).players())
                .extracting(GamePlayerInfo::id)
                .containsExactly(0, 1);
    }

    @Test
    @DisplayName("결과 표시 마지막 주기에 한 명만 남으면 다음 경기를 시작하지 않고 로비로 돌아간다")
    void returnsToLobbyWithOnePlayer() {
        // given
        finishTrainAfterDeparture();
        fixture.sessions.leave(GUEST);

        // when
        fixture.loop.tick(RESULT_END);

        // then
        assertThat(fixture.messages(HOST)).noneMatch(ServerMsg.LoadGame.class::isInstance);
        assertThat(fixture.firstMessage(HOST, ServerMsg.LobbyReturned.class).players())
                .extracting(PlayerInfo::id)
                .containsExactly(0);
    }

    private void finishTrainAfterDeparture() {
        fixture.startGameAtZero(HOST, GUEST, DEPARTED);
        fixture.sessions.leave(DEPARTED);
        fixture.sessions.receive(HOST, new ClientMsg.Pong(0));
        fixture.sessions.receive(GUEST, new ClientMsg.Pong(0));
        fixture.loop.tick(TRAIN_END);
        fixture.messages(HOST).clear();
        fixture.messages(GUEST).clear();
    }
}
