package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GameMoveBroadcastTest {
    private static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;

    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager);

    @Test
    @DisplayName("모든 참가자가 같은 예고와 돌진 좌표를 받고 마지막 강아지 제거도 반영한다")
    void broadcastsDogLifecycle() {
        // given
        List<List<ServerMsg>> responses = startGame(4);

        // when
        dispatcherLoop.tick(33);
        dispatcherLoop.tick(1_250);
        dispatcherLoop.tick(2_300);

        // then
        List<ServerMsg.DogWaveState> waves = dogWaves(responses.getFirst());
        assertThat(waves).hasSize(3);
        assertThat(responses)
                .allSatisfy(recipient -> assertThat(dogWaves(recipient)).isEqualTo(waves));
        List<DogState> warnings = waves.getFirst().dogs();
        assertThat(warnings)
                .hasSize(2)
                .allSatisfy(dog -> assertThat(dog.phase()).isEqualTo(DogState.Phase.WARNING));
        assertThat(waves.get(1).dogs())
                .containsExactlyElementsOf(warnings.stream()
                        .map(dog -> new DogState(
                                dog.id(),
                                dog.direction(),
                                dog.lane(),
                                DogState.Phase.CHARGING,
                                dog.x() + dog.direction().dx(),
                                dog.y() + dog.direction().dy()))
                        .toList());
        assertThat(waves.getLast().dogs()).isEmpty();
    }

    @Test
    @DisplayName("지연된 tick에서는 새 예고만 한 번 보내고 다음 33ms를 기다린다")
    void skipsMissedDogBroadcasts() {
        // given
        List<ServerMsg> recipient = startGame(2).getFirst();

        // when
        dispatcherLoop.tick(32);
        dispatcherLoop.tick(6_000);
        dispatcherLoop.tick(6_032);

        // then
        assertThat(dogWaves(recipient)).singleElement().satisfies(wave -> {
            assertThat(wave.dogs()).extracting(DogState::id).containsExactly(2L, 3L);
            assertThat(wave.dogs()).allSatisfy(dog -> assertThat(dog.phase()).isEqualTo(DogState.Phase.WARNING));
        });
    }

    private static List<ServerMsg.DogWaveState> dogWaves(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.DogWaveState.class::isInstance)
                .map(ServerMsg.DogWaveState.class::cast)
                .toList();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("경기 참가자 모두에게 본인을 포함한 같은 이동 상태를 보낸다")
    void sendsSameStateToEveryParticipant(int playerCount) {
        // given
        List<List<ServerMsg>> responses = startGame(playerCount);
        ServerMsg.Start start = startMessage(responses.getFirst());
        List<GamePlayerState> initialStates = start.players().stream()
                .map(player -> new GamePlayerState(player.id(), player.x(), player.y(), Direction.DOWN))
                .toList();
        ServerMsg.GameMoveState expected = new ServerMsg.GameMoveState(initialStates);

        // when
        dispatcherLoop.tick(33);

        // then
        for (List<ServerMsg> recipient : responses) {
            assertThat(gameMoveStates(recipient)).containsExactly(expected);
        }
    }

    @Test
    @DisplayName("로비에서는 경기 이동 상태를 보내지 않는다")
    void doesNotSendGameStateInLobby() {
        // given
        List<List<ServerMsg>> responses = joinPlayers(2);

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(responses.getFirst())).isEmpty();
        assertThat(dogWaves(responses.getFirst())).isEmpty();
    }

    @Test
    @DisplayName("화면 로딩이 끝나기 전에는 경기 이동 상태를 보내지 않는다")
    void doesNotSendGameStateWhileLoading() {
        // given
        List<List<ServerMsg>> responses = joinPlayers(2);
        requestStartAndReadLoadingId(responses.getFirst(), responses.size());

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(responses.getFirst())).isEmpty();
        assertThat(dogWaves(responses.getFirst())).isEmpty();
    }

    @Test
    @DisplayName("경기 상태 전송 간격 33ms가 지나기 전에는 보내지 않는다")
    void waitsForSendInterval() {
        // given
        List<List<ServerMsg>> responses = startGame(2);

        // when
        dispatcherLoop.tick(32);

        // then
        assertThat(gameMoveStates(responses.getFirst())).isEmpty();
    }

    @Test
    @DisplayName("같은 시각으로 주기를 다시 실행해도 이동 상태를 중복 전송하지 않는다")
    void doesNotSendTwiceAtSameTime() {
        // given
        List<List<ServerMsg>> responses = startGame(2);
        dispatcherLoop.tick(33);
        responses.getFirst().clear();

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(responses.getFirst())).isEmpty();
    }

    @Test
    @DisplayName("33ms가 다시 지나면 다음 이동 상태를 보낸다")
    void sendsAgainAfterNextInterval() {
        // given
        List<List<ServerMsg>> responses = startGame(2);
        dispatcherLoop.tick(33);
        responses.getFirst().clear();

        // when
        dispatcherLoop.tick(66);

        // then
        assertThat(gameMoveStates(responses.getFirst())).hasSize(1);
    }

    @Test
    @DisplayName("긴 주기 지연이 있어도 밀린 이동 상태를 몰아서 보내지 않는다")
    void sendsOnlyOneStateAfterLongDelay() {
        // given
        List<List<ServerMsg>> responses = startGame(2);

        // when
        dispatcherLoop.tick(1000);

        // then
        assertThat(gameMoveStates(responses.getFirst())).hasSize(1);
    }

    @Test
    @DisplayName("JOIN하지 않은 연결에는 경기 이동 상태를 보내지 않는다")
    void excludesUnjoinedConnection() {
        // given
        List<ServerMsg> unjoined = registerSession(900);
        startGame(2);

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(unjoined)).isEmpty();
        assertThat(dogWaves(unjoined)).isEmpty();
    }

    @Test
    @DisplayName("전송 시 공통 게임 인터페이스에서 갱신된 위치와 방향을 조회한다")
    void sendsUpdatedModelState() {
        // given
        List<List<ServerMsg>> responses = startGame(2);
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        dispatcherLoop.tick(0);

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(responses.getFirst()))
                .containsExactly(new ServerMsg.GameMoveState(List.of(
                        new GamePlayerState(0, 1.566, 1.5, Direction.RIGHT),
                        new GamePlayerState(1, 3.5, 3.5, Direction.DOWN))));
    }

    @Test
    @DisplayName("같은 주기에 퇴장한 참가자는 전송할 상태 목록에서 제외한다")
    void excludesDepartedPlayerFromState() {
        // given
        List<List<ServerMsg>> responses = startGame(3);
        sessionManager.leave(101);

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(dogWaves(responses.get(1))).isEmpty();
        assertThat(dogWaves(responses.getFirst())).hasSize(1);
        assertThat(gameMoveStates(responses.getFirst()))
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
    }

    @Test
    @DisplayName("퇴장한 연결에는 이후 경기 이동 상태를 보내지 않는다")
    void doesNotSendToDepartedSession() {
        // given
        List<List<ServerMsg>> responses = startGame(3);
        sessionManager.leave(101);
        dispatcherLoop.tick(1);
        responses.get(1).clear();

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(responses.get(1))).isEmpty();
    }

    @Test
    @DisplayName("같은 주기에 타임아웃된 참가자는 상태 목록과 수신 대상에서 제외한다")
    void excludesTimedOutPlayerBeforeBroadcast() {
        // given
        List<List<ServerMsg>> responses = startGame(3);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        sessionManager.receive(102, new ClientMsg.Pong(0));
        dispatcherLoop.tick(9_000);
        responses.forEach(List::clear);

        // when
        dispatcherLoop.tick(10_000);

        // then
        assertThat(dogWaves(responses.get(1))).isEmpty();
        assertThat(dogWaves(responses.getFirst())).hasSize(1);
        assertThat(gameMoveStates(responses.getFirst()))
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
        assertThat(gameMoveStates(responses.get(1))).isEmpty();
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

    private ServerMsg.Start startMessage(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.Start.class::isInstance)
                .map(ServerMsg.Start.class::cast)
                .findFirst()
                .orElseThrow();
    }

    private List<ServerMsg.GameMoveState> gameMoveStates(List<ServerMsg> responses) {
        return responses.stream()
                .filter(ServerMsg.GameMoveState.class::isInstance)
                .map(ServerMsg.GameMoveState.class::cast)
                .toList();
    }
}
