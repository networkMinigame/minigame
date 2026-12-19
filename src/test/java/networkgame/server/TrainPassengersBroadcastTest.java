package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.PlayerPassengers;
import networkgame.protocol.ServerMsg;
import networkgame.server.round.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TrainPassengersBroadcastTest {
    private static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;

    private final SessionManager sessionManager = new SessionManager();

    @Test
    @DisplayName("열차 경기는 START 바로 다음에 승객 배치를 보낸다")
    void sendsPassengersRightAfterStart() {
        // given
        DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingTrain());
        List<List<ServerMsg>> responses = joinPlayers(dispatcherLoop, 2);

        // when
        startGame(dispatcherLoop, responses);

        // then
        List<ServerMsg> recipient = responses.getFirst();
        int startIndex = indexOf(recipient, ServerMsg.Start.class);
        assertThat(recipient.get(startIndex + 1)).isInstanceOf(ServerMsg.TrainPassengers.class);
    }

    @Test
    @DisplayName("승객 배치는 참가자별 목록을 START 순서로 담는다")
    void ordersPlayerPassengersByStartOrder() {
        // given
        DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingTrain());
        List<List<ServerMsg>> responses = joinPlayers(dispatcherLoop, 3);

        // when
        startGame(dispatcherLoop, responses);

        // then
        List<ServerMsg> recipient = responses.getFirst();
        assertThat(trainPassengers(recipient).getFirst().players())
                .extracting(PlayerPassengers::playerId)
                .isEqualTo(startOrderPlayerIds(recipient));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("참가자 모두에게 같은 승객 배치를 보낸다")
    void sendsSamePassengersToEveryone(int playerCount) {
        // given
        DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingTrain());
        List<List<ServerMsg>> responses = joinPlayers(dispatcherLoop, playerCount);

        // when
        startGame(dispatcherLoop, responses);

        // then
        List<ServerMsg.TrainPassengers> firstReceived = trainPassengers(responses.getFirst());
        assertThat(responses)
                .allSatisfy(recipient ->
                        assertThat(trainPassengers(recipient)).isNotEmpty().isEqualTo(firstReceived));
    }

    @Test
    @DisplayName("경기가 이어져도 승객 배치는 한 번만 보낸다")
    void sendsPassengersOnce() {
        // given
        DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingTrain());
        List<List<ServerMsg>> responses = joinPlayers(dispatcherLoop, 2);
        startGame(dispatcherLoop, responses);

        // when
        dispatcherLoop.tick(33);
        dispatcherLoop.tick(66);

        // then
        assertThat(trainPassengers(responses.getFirst())).hasSize(1);
    }

    @Test
    @DisplayName("돌진 피하기 경기에는 승객 배치를 보내지 않는다")
    void doesNotSendPassengersForDodge() {
        // given
        DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());
        List<List<ServerMsg>> responses = joinPlayers(dispatcherLoop, 2);

        // when
        startGame(dispatcherLoop, responses);

        // then
        assertThat(trainPassengers(responses.getFirst())).isEmpty();
    }

    private void startGame(DispatcherLoop dispatcherLoop, List<List<ServerMsg>> responses) {
        long loadingId = requestStart(dispatcherLoop, responses);
        completeLoading(dispatcherLoop, responses.size(), loadingId);
    }

    private long requestStart(DispatcherLoop dispatcherLoop, List<List<ServerMsg>> responses) {
        for (int index = 1; index < responses.size(); index++) {
            sessionManager.receive(100 + index, new ClientMsg.Ready(true));
        }
        sessionManager.receive(100, new ClientMsg.StartRequest());
        dispatcherLoop.tick(LOADING_START_MILLIS);
        return loadingIdOf(responses.getFirst());
    }

    private void completeLoading(DispatcherLoop dispatcherLoop, int playerCount, long loadingId) {
        for (int index = 0; index < playerCount; index++) {
            sessionManager.receive(100 + index, new ClientMsg.LoadComplete(loadingId));
        }
        dispatcherLoop.tick(0);
    }

    private List<List<ServerMsg>> joinPlayers(DispatcherLoop dispatcherLoop, int playerCount) {
        List<List<ServerMsg>> responses = new ArrayList<>();
        for (int index = 0; index < playerCount; index++) {
            long sessionId = 100L + index;
            responses.add(registerSession(sessionId));
            sessionManager.receive(sessionId, new ClientMsg.Join("참가자" + index, index));
        }
        dispatcherLoop.tick(LOADING_START_MILLIS);
        return responses;
    }

    private List<ServerMsg> registerSession(long sessionId) {
        List<ServerMsg> responses = new ArrayList<>();
        sessionManager.register(sessionId, new Session(new Socket(), sessionId, sessionManager) {
            @Override
            public void send(ServerMsg serverMsg) {
                responses.add(serverMsg);
            }
        });
        return responses;
    }

    private static long loadingIdOf(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.LoadGame.class::isInstance)
                .map(ServerMsg.LoadGame.class::cast)
                .findFirst()
                .orElseThrow()
                .loadingId();
    }

    private static int indexOf(List<ServerMsg> responses, Class<? extends ServerMsg> messageType) {
        for (int index = 0; index < responses.size(); index++) {
            if (messageType.isInstance(responses.get(index))) {
                return index;
            }
        }
        throw new AssertionError(messageType.getSimpleName() + " 메시지를 받지 못했습니다.");
    }

    private static List<Integer> startOrderPlayerIds(List<ServerMsg> responses) {
        ServerMsg.Start start = (ServerMsg.Start) responses.get(indexOf(responses, ServerMsg.Start.class));
        return start.players().stream().map(GamePlayerInfo::id).toList();
    }

    private static List<ServerMsg.TrainPassengers> trainPassengers(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.TrainPassengers.class::isInstance)
                .map(ServerMsg.TrainPassengers.class::cast)
                .toList();
    }
}
