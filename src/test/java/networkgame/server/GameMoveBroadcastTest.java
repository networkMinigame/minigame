package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameMoveBroadcastTest {
    private static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;
    private static final long EXPECTED_RESULT_DISPLAY_MILLIS = 5_000;
    private static final long RESULT_TICK_MILLIS = 33;
    private static final long RESULT_DISPLAY_END_AFTER_DEPARTURE = RESULT_TICK_MILLIS + EXPECTED_RESULT_DISPLAY_MILLIS;

    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Test
    @DisplayName("JOIN하지 않은 연결에는 경기 이동 상태를 보내지 않는다")
    void excludesUnjoinedConnection() {
        // given
        List<ServerMsg> unjoined = registerSession(900);
        startGame(2);

        // when
        dispatcherLoop.tick(RESULT_TICK_MILLIS);

        // then
        assertThat(unjoined).isEmpty();
    }

    private static final long TIMEOUT_TICK = 10_000;

    private List<List<ServerMsg>> prepareTimeout() {
        List<List<ServerMsg>> responses = startGame(3);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        sessionManager.receive(102, new ClientMsg.Pong(0));
        dispatcherLoop.tick(TIMEOUT_TICK - 1_000);
        responses.forEach(List::clear);
        return responses;
    }

    @Test
    @DisplayName("응답 시간이 초과된 참가자를 이동 상태에서 제외한다")
    void excludesTimedOutPlayerFromMoves() {
        // given
        List<List<ServerMsg>> responses = prepareTimeout();

        // when
        dispatcherLoop.tick(TIMEOUT_TICK);

        // then
        assertThat(gameMoveStates(responses.getFirst()))
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
        assertThat(gameMoveStates(responses.get(1))).isEmpty();
    }

    @Test
    @DisplayName("응답 시간이 초과된 참가자를 강아지 상태 수신자에서 제외한다")
    void excludesTimedOutPlayerFromDogWaves() {
        // given
        List<List<ServerMsg>> responses = prepareTimeout();

        // when
        dispatcherLoop.tick(TIMEOUT_TICK);

        // then
        assertThat(responses.get(1)).noneMatch(ServerMsg.DogWaveState.class::isInstance);
        assertThat(responses.getFirst()).anyMatch(ServerMsg.DogWaveState.class::isInstance);
    }

    @Test
    @DisplayName("같은 주기에 전원이 퇴장하면 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenEveryoneLeavesInOneTick() {
        // given
        startGame(2);
        sessionManager.leave(100);
        sessionManager.leave(101);

        dispatcherLoop.tick(RESULT_TICK_MILLIS);

        // when
        List<ServerMsg> received = joinNewPlayer(RESULT_TICK_MILLIS + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    @Test
    @DisplayName("결과 단계에서 마지막 참가자가 나가도 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenWinnerLeavesResultPhase() {
        // given
        startGame(2);
        sessionManager.leave(101);
        dispatcherLoop.tick(RESULT_TICK_MILLIS);

        sessionManager.leave(100);
        dispatcherLoop.tick(2 * RESULT_TICK_MILLIS);

        // when
        List<ServerMsg> received = joinNewPlayer(2 * RESULT_TICK_MILLIS + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    private List<ServerMsg> joinNewPlayer(long nowMillis) {
        List<ServerMsg> newPlayer = registerSession(900);
        sessionManager.receive(900, new ClientMsg.Join("새참가자", 0));
        dispatcherLoop.tick(nowMillis);
        return newPlayer;
    }

    @Test
    @DisplayName("연결이 남은 참가자에게만 결과를 전송한다")
    void sendsFinalResultOnlyToConnectedParticipant() {
        // given
        List<ServerMsg> unjoined = registerSession(900);
        List<List<ServerMsg>> responses = startGame(3);
        queueTwoDepartures();

        // when
        dispatcherLoop.tick(RESULT_TICK_MILLIS);

        // then
        assertThat(responses.getFirst()).anyMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(responses.get(1)).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(responses.get(2)).noneMatch(ServerMsg.GameResult.class::isInstance);
        assertThat(unjoined).noneMatch(ServerMsg.GameResult.class::isInstance);
    }

    @Test
    @DisplayName("결과 뒤 로비에 복귀하면 명단 다음에 준비 상태를 보낸다")
    void announcesRosterBeforeReadyState() {
        // given
        List<ServerMsg> remaining = finishDodgeAfterGuestLeaves();

        // when
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // then
        assertThat(remaining)
                .startsWith(
                        new ServerMsg.LobbyReturned(List.of(new PlayerInfo(0, "참가자0", 0, 836, 470, Direction.DOWN))),
                        new ServerMsg.ReadyState(0, List.of(0)));
    }

    @Test
    @DisplayName("결과 뒤 로비로 복귀하면 새 참가자가 입장할 수 있다")
    void acceptsNewPlayerAfterReturningToLobby() {
        // given
        finishDodgeAfterGuestLeaves();
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // when
        List<ServerMsg> received = joinNewPlayer(RESULT_DISPLAY_END_AFTER_DEPARTURE + 1);

        // then
        assertThat(received).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    private List<ServerMsg> finishDodgeAfterGuestLeaves() {
        List<ServerMsg> remaining = startGame(2).getFirst();
        sessionManager.leave(101);
        dispatcherLoop.tick(RESULT_TICK_MILLIS);
        remaining.clear();
        return remaining;
    }

    private void queueTwoDepartures() {
        sessionManager.leave(101);
        sessionManager.leave(102);
    }

    private List<List<ServerMsg>> startGame(int playerCount) {
        List<List<ServerMsg>> responses = joinPlayers(playerCount);
        long loadingId = requestStartAndReadLoadingId(responses.getFirst(), responses.size());
        for (int index = 0; index < playerCount; index++) {
            sessionManager.receive(100 + index, new ClientMsg.LoadComplete(loadingId));
            sessionManager.receive(100 + index, new ClientMsg.Pong(0));
        }
        dispatcherLoop.tick(0);
        return responses;
    }

    private List<List<ServerMsg>> joinPlayers(int playerCount) {
        List<List<ServerMsg>> responses = new ArrayList<>();
        for (int index = 0; index < playerCount; index++) {
            long sessionId = 100L + index;
            responses.add(registerSession(sessionId));
            sessionManager.receive(sessionId, new ClientMsg.Join("참가자" + index, index));
        }
        dispatcherLoop.tick(LOADING_START_MILLIS);
        return responses;
    }

    private long requestStartAndReadLoadingId(List<ServerMsg> responses, int playerCount) {
        for (int index = 1; index < playerCount; index++) {
            sessionManager.receive(100 + index, new ClientMsg.Ready(true));
        }
        sessionManager.receive(100, new ClientMsg.StartRequest());
        dispatcherLoop.tick(LOADING_START_MILLIS);
        return readLoadingId(responses);
    }

    private long readLoadingId(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.LoadGame.class::isInstance)
                .map(ServerMsg.LoadGame.class::cast)
                .findFirst()
                .orElseThrow()
                .loadingId();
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

    private List<ServerMsg.GameMoveState> gameMoveStates(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.GameMoveState.class::isInstance)
                .map(ServerMsg.GameMoveState.class::cast)
                .toList();
    }
}
