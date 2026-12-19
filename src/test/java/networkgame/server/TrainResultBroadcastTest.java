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
    private static final long RESULT_DISPLAY_MILLIS = 5_000;
    private static final long BEFORE_DEADLINE = TIME_LIMIT_MILLIS - 1;

    private final SessionManager sessions = new SessionManager();
    private final DispatcherLoop dispatcher = new DispatcherLoop(sessions, FixedIndexRandom.pickingTrain());
    private final List<ServerMsg> hostMessages = register(HOST);
    private final List<ServerMsg> guestMessages = register(GUEST);

    @BeforeEach
    void prepareTrainInProgress() {
        startTrainAtTimeZero();
        respondToPing();
        dispatcher.tick(TIME_LIMIT_MILLIS / 2);
        hostMessages.clear();
        guestMessages.clear();
    }

    private void startTrainAtTimeZero() {
        sessions.receive(HOST, new ClientMsg.Join("모카", 0));
        sessions.receive(GUEST, new ClientMsg.Join("구름", 1));
        sessions.receive(GUEST, new ClientMsg.Ready(true));
        sessions.receive(HOST, new ClientMsg.StartRequest());
        dispatcher.tick(-LoadingTiming.MIN_LOADING_MILLIS);

        long loadingId =
                messagesOf(hostMessages, ServerMsg.LoadGame.class).getFirst().loadingId();
        sessions.receive(HOST, new ClientMsg.LoadComplete(loadingId));
        sessions.receive(GUEST, new ClientMsg.LoadComplete(loadingId));
        dispatcher.tick(0);
    }

    @Test
    @DisplayName("모두 답을 보내도 마감 전에는 다른 참가자에게 답이나 결과를 보내지 않는다")
    void keepsCountsPrivate() {
        // given
        sessions.receive(HOST, new ClientMsg.TrainCount(1));
        sessions.receive(GUEST, new ClientMsg.TrainCount(2));

        // when
        dispatcher.tick(BEFORE_DEADLINE);

        // then
        assertThat(hostMessages).hasOnlyElementsOfTypes(ServerMsg.GameMoveState.class, ServerMsg.Ping.class);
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
        assertThat(winner()).isEqualTo("구름");
    }

    @Test
    @DisplayName("연결된 참가자마다 같은 열차 결과를 한 번만 보낸다")
    void sendsOneResultPerPlayer() {
        // given
        ServerMsg.GameResult expected = new ServerMsg.GameResult(
                MiniGameType.TRAIN, List.of(new GameStanding(0, "모카", 0, 1), new GameStanding(1, "구름", 1, 1)));

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS);
        dispatcher.tick(TIME_LIMIT_MILLIS + 1);

        // then
        assertThat(messagesOf(hostMessages, ServerMsg.GameResult.class)).containsExactly(expected);
        assertThat(messagesOf(guestMessages, ServerMsg.GameResult.class)).containsExactly(expected);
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
        assertThat(winner()).isEqualTo("구름");
    }

    @Test
    @DisplayName("퇴장한 참가자와 입장하지 않은 연결에는 결과를 보내지 않는다")
    void excludesDisconnectedAndUnjoinedSessions() {
        // given
        List<ServerMsg> unjoined = register(NEWCOMER);
        sessions.leave(GUEST);

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // then
        assertThat(guestMessages).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(unjoined).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("열차 결과를 5초간 표시한 뒤 남은 돌진 피하기를 로딩한다")
    void loadsDodgeAfterTrain() {
        // given
        respondToPing();
        dispatcher.tick(TIME_LIMIT_MILLIS);

        // when
        dispatcher.tick(TIME_LIMIT_MILLIS + RESULT_DISPLAY_MILLIS);

        // then
        assertThat(messagesOf(hostMessages, ServerMsg.LoadGame.class))
                .extracting(ServerMsg.LoadGame::gameType)
                .containsExactly(MiniGameType.DODGE);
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
        leaveTogetherAt(TIME_LIMIT_MILLIS + 1);

        // when
        List<ServerMsg> messages = joinNewPlayerAt(TIME_LIMIT_MILLIS + 2);

        // then
        assertThat(messages).anyMatch(ServerMsg.Welcome.class::isInstance);
    }

    private void respondToPing() {
        sessions.receive(HOST, new ClientMsg.Pong(0));
        sessions.receive(GUEST, new ClientMsg.Pong(0));
    }

    private String winner() {
        ServerMsg.GameResult result =
                messagesOf(hostMessages, ServerMsg.GameResult.class).getFirst();
        return result.standings().getFirst().name();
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

    private static <T extends ServerMsg> List<T> messagesOf(List<ServerMsg> messages, Class<T> type) {
        return messages.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
