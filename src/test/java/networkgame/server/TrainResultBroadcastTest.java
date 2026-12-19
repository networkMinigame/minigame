package networkgame.server;

import static networkgame.game.train.carriage.TrainCarriage.TIME_LIMIT_MILLIS;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GameStanding;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainResultBroadcastTest {
    private static final long HOST = 100;
    private static final long GUEST = 200;
    private static final long NEWCOMER = 300;
    private static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;
    private static final long GAME_START_MILLIS = 0;
    private static final long MID_GAME_MILLIS = TIME_LIMIT_MILLIS / 2;
    private static final long BEFORE_DEADLINE = TIME_LIMIT_MILLIS - 1;
    private static final long AFTER_DEADLINE = TIME_LIMIT_MILLIS + 1;
    private static final long AFTER_RESULT_DEPARTURE = AFTER_DEADLINE + 1;
    private static final long RESULT_DISPLAY_MILLIS = 5_000;
    private static final long RESULT_END_MILLIS = TIME_LIMIT_MILLIS + RESULT_DISPLAY_MILLIS;
    private static final long BEFORE_RESULT_END = RESULT_END_MILLIS - 1;

    private final SessionManager sessions = new SessionManager();
    private final DispatcherLoop dispatcher = new DispatcherLoop(sessions, FixedIndexRandom.pickingTrain());
    private final List<ServerMsg> hostMessages = register(HOST);
    private final List<ServerMsg> guestMessages = register(GUEST);
    private int guestPlayerId;

    @BeforeEach
    void prepareTrainInProgress() {
        long loadingId = requestTrainGame();
        completeLoading(loadingId);
        guestPlayerId = firstMessage(guestMessages, ServerMsg.Welcome.class).id();
        respondToPing();
        dispatcher.tick(MID_GAME_MILLIS);
        hostMessages.clear();
        guestMessages.clear();
    }

    private long requestTrainGame() {
        sessions.receive(HOST, new ClientMsg.Join("모카", 0));
        sessions.receive(GUEST, new ClientMsg.Join("구름", 1));
        sessions.receive(GUEST, new ClientMsg.Ready(true));
        sessions.receive(HOST, new ClientMsg.StartRequest());
        dispatcher.tick(LOADING_START_MILLIS);
        return firstMessage(hostMessages, ServerMsg.LoadGame.class).loadingId();
    }

    private void completeLoading(long loadingId) {
        sessions.receive(HOST, new ClientMsg.LoadComplete(loadingId));
        sessions.receive(GUEST, new ClientMsg.LoadComplete(loadingId));
        dispatcher.tick(GAME_START_MILLIS);
    }

    @Test
    @DisplayName("다른 참가자가 답을 보내도 방장에게 전달하지 않는다")
    void keepsCountsPrivate() {
        // given
        sessions.receive(GUEST, new ClientMsg.TrainCount(2));

        // when
        dispatcher.tick(BEFORE_DEADLINE);

        // then
        assertThat(hostMessages).hasOnlyElementsOfTypes(ServerMsg.GameMoveState.class, ServerMsg.Ping.class);
    }

    @Test
    @DisplayName("전원이 답을 보내도 마감 전에는 결과를 보내지 않는다")
    void waitsForDeadline() {
        // given
        sessions.receive(HOST, new ClientMsg.TrainCount(1));
        sessions.receive(GUEST, new ClientMsg.TrainCount(2));

        // when
        dispatcher.tick(BEFORE_DEADLINE);

        // then
        assertThat(hostMessages).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("마감한 주기에 읽은 답은 결과에 반영하지 않는다")
    void ignoresCountOnDeadlineTick() {
        // given
        sessions.receive(GUEST, new ClientMsg.TrainCount(1));
        dispatcher.tick(BEFORE_DEADLINE);

        // when
        sessions.receive(HOST, new ClientMsg.TrainCount(2));
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(guestPlayerId);
    }

    @Test
    @DisplayName("연결된 참가자들은 마감 시 같은 열차 결과를 받는다")
    void sendsSameTrainResultToPlayers() {
        // given
        sessions.receive(GUEST, new ClientMsg.TrainCount(1));
        dispatcher.tick(BEFORE_DEADLINE);

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // then
        ServerMsg.GameResult result = firstMessage(hostMessages, ServerMsg.GameResult.class);
        assertThat(result.gameType()).isEqualTo(MiniGameType.TRAIN);
        assertThat(firstMessage(guestMessages, ServerMsg.GameResult.class)).isEqualTo(result);
    }

    @Test
    @DisplayName("마감 이후에도 열차 결과는 한 번만 보낸다")
    void sendsResultOnlyOnce() {
        // given
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // when
        dispatcher.tick(AFTER_DEADLINE);

        // then
        assertSingleResult(hostMessages);
        assertSingleResult(guestMessages);
    }

    @Test
    @DisplayName("퇴장한 참가자도 마지막 답으로 순위에 남는다")
    void retainsDepartedAnswer() {
        // given
        sessions.receive(GUEST, new ClientMsg.TrainCount(1));
        sessions.leave(GUEST);
        dispatcher.tick(BEFORE_DEADLINE);

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(winnerIds()).containsExactly(guestPlayerId);
    }

    @Test
    @DisplayName("퇴장한 참가자에게 결과를 보내지 않는다")
    void excludesDepartedPlayer() {
        // given
        sessions.leave(GUEST);

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(guestMessages).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("입장하지 않은 연결에는 결과를 보내지 않는다")
    void excludesUnjoinedSession() {
        // given
        List<ServerMsg> unjoined = register(NEWCOMER);

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(unjoined).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("결과 표시 시간이 끝나기 전에는 다음 경기를 로딩하지 않는다")
    void waitsForResultDisplay() {
        // given
        finishTrainWithBothPlayers();

        // when
        dispatcher.tick(BEFORE_RESULT_END);

        // then
        assertThat(hostMessages).noneMatch(ServerMsg.LoadGame.class::isInstance);
    }

    @Test
    @DisplayName("열차 결과 표시가 끝나면 남은 돌진 피하기를 로딩한다")
    void loadsDodgeAfterTrain() {
        // given
        finishTrainWithBothPlayers();

        // when
        dispatcher.tick(RESULT_END_MILLIS);

        // then
        assertThat(firstMessage(hostMessages, ServerMsg.LoadGame.class).gameType())
                .isEqualTo(MiniGameType.DODGE);
    }

    @Test
    @DisplayName("열차 경기 중 전원이 퇴장하면 바로 새 입장을 받는다")
    void resetsEmptyTrain() {
        // given
        leaveTogetherAt(BEFORE_DEADLINE);

        // when
        List<ServerMsg> messages = joinNewPlayerAt(TIME_LIMIT_MILLIS);

        // then
        assertThat(messages).anyMatch(ServerMsg.Welcome.class::isInstance);
    }

    @Test
    @DisplayName("열차 결과 표시 중 전원이 퇴장하면 바로 새 입장을 받는다")
    void resetsEmptyResult() {
        // given
        dispatcher.tick(TIME_LIMIT_MILLIS);
        leaveTogetherAt(AFTER_DEADLINE);

        // when
        List<ServerMsg> messages = joinNewPlayerAt(AFTER_RESULT_DEPARTURE);

        // then
        assertThat(messages).anyMatch(ServerMsg.Welcome.class::isInstance);
    }

    private void finishTrainWithBothPlayers() {
        respondToPing();
        dispatcher.tick(TIME_LIMIT_MILLIS);
    }

    private void respondToPing() {
        sessions.receive(HOST, new ClientMsg.Pong(0));
        sessions.receive(GUEST, new ClientMsg.Pong(0));
    }

    private List<Integer> winnerIds() {
        ServerMsg.GameResult result = firstMessage(hostMessages, ServerMsg.GameResult.class);
        return result.standings().stream()
                .filter(standing -> standing.rank() == 1)
                .map(GameStanding::playerId)
                .toList();
    }

    private void leaveTogetherAt(long nowMillis) {
        sessions.leave(HOST);
        sessions.leave(GUEST);
        dispatcher.tick(nowMillis);
    }

    private List<ServerMsg> joinNewPlayerAt(long nowMillis) {
        List<ServerMsg> messages = register(NEWCOMER);
        sessions.receive(NEWCOMER, new ClientMsg.Join("별", 0));
        dispatcher.tick(nowMillis);
        return messages;
    }

    private List<ServerMsg> register(long sessionId) {
        List<ServerMsg> messages = new ArrayList<>();
        sessions.register(sessionId, new Session(new Socket(), sessionId, sessions) {
            @Override
            public void send(ServerMsg message) {
                messages.add(message);
            }
        });
        return messages;
    }

    private static void assertSingleResult(List<ServerMsg> messages) {
        assertThat(messages).filteredOn(ServerMsg.GameResult.class::isInstance).hasSize(1);
    }

    private static <T extends ServerMsg> T firstMessage(List<ServerMsg> messages, Class<T> type) {
        return messages.stream()
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst()
                .orElseThrow();
    }
}
