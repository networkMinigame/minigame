package networkgame.server;

import static networkgame.game.train.carriage.TrainCarriage.TIME_LIMIT_MILLIS;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainResultBroadcastTest {
    private static final long HOST = 100;
    private static final long GUEST = 200;
    private static final long NEWCOMER = 300;
    private static final long MID_GAME_MILLIS = TIME_LIMIT_MILLIS / 2;
    private static final long BEFORE_DEADLINE = TIME_LIMIT_MILLIS - 1;
    private static final long AFTER_DEADLINE = TIME_LIMIT_MILLIS + 1;
    private static final long AFTER_RESULT_DEPARTURE = AFTER_DEADLINE + 1;
    private static final long RESULT_DISPLAY_MILLIS = 5_000;
    private static final long RESULT_END_MILLIS = TIME_LIMIT_MILLIS + RESULT_DISPLAY_MILLIS;
    private static final long BEFORE_RESULT_END = RESULT_END_MILLIS - 1;

    @AutoClose
    private final DispatcherFixture dispatcherFixture = new DispatcherFixture(FixedIndexRandom.pickingTrain());

    private List<ServerMsg> hostMessages;
    private List<ServerMsg> guestMessages;
    private int guestPlayerId;

    @BeforeEach
    void prepareTrainInProgress() {
        dispatcherFixture.startGameAtZero(HOST, GUEST);
        hostMessages = dispatcherFixture.messages(HOST);
        guestMessages = dispatcherFixture.messages(GUEST);
        guestPlayerId =
                dispatcherFixture.firstMessage(GUEST, ServerMsg.Welcome.class).id();
        respondToPing();
        dispatcherFixture.dispatcherLoop.tick(MID_GAME_MILLIS);
        hostMessages.clear();
        guestMessages.clear();
    }

    @Test
    @DisplayName("다른 참가자가 답을 보내도 방장에게 전달하지 않는다")
    void keepsCountsPrivate() {
        // given
        dispatcherFixture.sessionManager.receive(GUEST, new ClientMsg.TrainCount(2));

        // when
        dispatcherFixture.dispatcherLoop.tick(BEFORE_DEADLINE);

        // then
        assertThat(hostMessages).hasOnlyElementsOfTypes(ServerMsg.GameMoveState.class, ServerMsg.Ping.class);
    }

    @Test
    @DisplayName("전원이 답을 보내도 마감 전에는 결과를 보내지 않는다")
    void waitsForDeadline() {
        // given
        dispatcherFixture.sessionManager.receive(HOST, new ClientMsg.TrainCount(1));
        dispatcherFixture.sessionManager.receive(GUEST, new ClientMsg.TrainCount(2));

        // when
        dispatcherFixture.dispatcherLoop.tick(BEFORE_DEADLINE);

        // then
        assertThat(hostMessages).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("마감한 주기에 읽은 답은 결과에 반영하지 않는다")
    void ignoresCountOnDeadlineTick() {
        // given
        dispatcherFixture.sessionManager.receive(GUEST, new ClientMsg.TrainCount(1));
        dispatcherFixture.dispatcherLoop.tick(BEFORE_DEADLINE);

        // when
        dispatcherFixture.sessionManager.receive(HOST, new ClientMsg.TrainCount(2));
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(guestPlayerId);
    }

    @Test
    @DisplayName("연결된 참가자들은 마감 시 같은 열차 결과를 받는다")
    void sendsSameTrainResultToPlayers() {
        // given
        dispatcherFixture.sessionManager.receive(GUEST, new ClientMsg.TrainCount(1));
        dispatcherFixture.dispatcherLoop.tick(BEFORE_DEADLINE);

        // when
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);

        // then
        ServerMsg.GameResult result = dispatcherFixture.firstMessage(HOST, ServerMsg.GameResult.class);
        assertThat(result.gameType()).isEqualTo(MiniGameType.TRAIN);
        assertThat(dispatcherFixture.firstMessage(GUEST, ServerMsg.GameResult.class))
                .isEqualTo(result);
    }

    @Test
    @DisplayName("마감 이후에도 열차 결과는 한 번만 보낸다")
    void sendsResultOnlyOnce() {
        // given
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);

        // when
        dispatcherFixture.dispatcherLoop.tick(AFTER_DEADLINE);

        // then
        assertSingleResult(hostMessages);
        assertSingleResult(guestMessages);
    }

    @Test
    @DisplayName("퇴장한 참가자도 마지막 답으로 순위에 남는다")
    void retainsDepartedAnswer() {
        // given
        dispatcherFixture.sessionManager.receive(GUEST, new ClientMsg.TrainCount(1));
        dispatcherFixture.sessionManager.leave(GUEST);
        dispatcherFixture.dispatcherLoop.tick(BEFORE_DEADLINE);

        // when
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(guestPlayerId);
    }

    @Test
    @DisplayName("퇴장한 참가자에게 결과를 보내지 않는다")
    void excludesDepartedPlayer() {
        // given
        dispatcherFixture.sessionManager.leave(GUEST);

        // when
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(guestMessages).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("입장하지 않은 연결에는 결과를 보내지 않는다")
    void excludesUnjoinedSession() {
        // given
        List<ServerMsg> unjoined = dispatcherFixture.connect(NEWCOMER);

        // when
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(unjoined).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("결과 표시 시간이 끝나기 전에는 다음 경기를 로딩하지 않는다")
    void waitsForResultDisplay() {
        // given
        finishTrainWithBothPlayers();

        // when
        dispatcherFixture.dispatcherLoop.tick(BEFORE_RESULT_END);

        // then
        assertThat(hostMessages).noneMatch(ServerMsg.LoadGame.class::isInstance);
    }

    @Test
    @DisplayName("열차 결과 표시가 끝나면 남은 돌진 피하기를 로딩한다")
    void loadsDodgeAfterTrain() {
        // given
        finishTrainWithBothPlayers();

        // when
        dispatcherFixture.dispatcherLoop.tick(RESULT_END_MILLIS);

        // then
        assertThat(dispatcherFixture
                        .firstMessage(HOST, ServerMsg.LoadGame.class)
                        .gameType())
                .isEqualTo(MiniGameType.DODGE);
    }

    @Test
    @DisplayName("열차 경기 중 전원이 퇴장하면 바로 새 입장을 받는다")
    void resetsEmptyTrain() {
        // given
        leaveTogetherAt(BEFORE_DEADLINE);

        // when
        List<ServerMsg> messages = dispatcherFixture.joinAt(NEWCOMER, "별", 0, TIME_LIMIT_MILLIS);

        // then
        assertThat(messages).anyMatch(ServerMsg.Welcome.class::isInstance);
    }

    @Test
    @DisplayName("열차 결과 표시 중 전원이 퇴장하면 바로 새 입장을 받는다")
    void resetsEmptyResult() {
        // given
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);
        leaveTogetherAt(AFTER_DEADLINE);

        // when
        List<ServerMsg> messages = dispatcherFixture.joinAt(NEWCOMER, "별", 0, AFTER_RESULT_DEPARTURE);

        // then
        assertThat(messages).anyMatch(ServerMsg.Welcome.class::isInstance);
    }

    private void finishTrainWithBothPlayers() {
        respondToPing();
        dispatcherFixture.dispatcherLoop.tick(TIME_LIMIT_MILLIS);
    }

    private void respondToPing() {
        dispatcherFixture.sessionManager.receive(HOST, new ClientMsg.Pong(0));
        dispatcherFixture.sessionManager.receive(GUEST, new ClientMsg.Pong(0));
    }

    private List<Integer> winnerIds() {
        ServerMsg.GameResult result = dispatcherFixture.firstMessage(HOST, ServerMsg.GameResult.class);
        return result.standings().stream()
                .filter(standing -> standing.rank() == 1)
                .map(GameStanding::playerId)
                .toList();
    }

    private void leaveTogetherAt(long nowMillis) {
        dispatcherFixture.sessionManager.leave(HOST);
        dispatcherFixture.sessionManager.leave(GUEST);
        dispatcherFixture.dispatcherLoop.tick(nowMillis);
    }

    private static void assertSingleResult(List<ServerMsg> messages) {
        assertThat(messages).filteredOn(ServerMsg.GameResult.class::isInstance).hasSize(1);
    }
}
