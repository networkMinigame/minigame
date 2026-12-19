package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.Socket;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatcherMovementTest {
    // 경기 시작(START)이 0ms에 오도록 입장과 로딩을 최소 로딩 시간만큼 앞서 시작한다.
    private static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;

    private final SessionManager sessionManager = new SessionManager();
    private final DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());
    private final Map<Long, List<ServerMsg>> outgoing = new LinkedHashMap<>();
    private final List<Socket> sockets = new ArrayList<>();
    private final List<Long> participantSessions = new ArrayList<>();
    private List<GamePlayerState> startingPlayerStates = List.of();

    @AfterEach
    void closeSockets() throws Exception {
        for (Socket socket : sockets) socket.close();
    }

    @Test
    @DisplayName("이번 주기에 도착한 입력을 지난 시간 전체에 소급 적용하지 않는다")
    void doesNotApplyNewInputRetroactively() {
        // given
        startMatch(2);
        DodgeArena.Position before = positionOf(0);
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));

        // when
        dispatcherLoop.tick(500);

        // then
        assertThat(positionOf(0)).isEqualTo(before);
    }

    @Test
    @DisplayName("경기 중에는 로비 좌표 MOVE를 반영하거나 다른 참가자에게 보내지 않는다")
    void ignoresLobbyCoordinatesDuringMatch() {
        // given
        startMatch(2);
        outgoing.values().forEach(List::clear);
        sessionManager.receive(100, new ClientMsg.Move(900, 500, Direction.RIGHT));

        // when
        dispatcherLoop.tick(500);

        // then
        assertThat(outgoing.get(200L)).noneMatch(ServerMsg.Moved.class::isInstance);
        assertThat(positionOf(0)).isEqualTo(new DodgeArena.Position(1.5, 1.5));
    }

    @Test
    @DisplayName("로딩 중 받은 방향 입력은 경기 시작 뒤에도 남지 않는다")
    void ignoresInputDuringLoading() {
        // given
        long loadingId = beginLoading(2);
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        dispatcherLoop.tick(0);
        completeLoadingForAllPlayers(loadingId, 0);

        // when
        dispatcherLoop.tick(500);

        // then
        assertThat(positionOf(0)).isEqualTo(new DodgeArena.Position(1.5, 1.5));
    }

    @Test
    @DisplayName("로비에서 보낸 경기 방향 입력은 시작 후에도 적용되지 않는다")
    void ignoresGameInputInLobby() {
        // given
        joinPlayers(2);
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        dispatcherLoop.tick(LOADING_START_MILLIS);
        long loadingId = requestStart();
        completeLoadingForAllPlayers(loadingId, 0);

        // when
        dispatcherLoop.tick(500);

        // then
        assertThat(positionOf(0)).isEqualTo(new DodgeArena.Position(1.5, 1.5));
    }

    @Test
    @DisplayName("퇴장 후 늦게 온 입력으로 참가자가 상태 목록에 다시 나타나지 않는다")
    void excludesDepartedPlayerAfterLateInput() {
        // given
        startMatch(2);
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        dispatcherLoop.tick(0);
        dispatcherLoop.tick(100);
        sessionManager.leave(100);
        dispatcherLoop.tick(100);
        outgoing.get(100L).clear();

        // when
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.DOWN)));
        dispatcherLoop.tick(600);

        // then
        assertThat(outgoing.get(200L))
                .filteredOn(ServerMsg.GameMoveState.class::isInstance)
                .last()
                .satisfies(serverMsg -> assertThat(((ServerMsg.GameMoveState) serverMsg).players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(1));
        assertThat(outgoing.get(100L)).noneMatch(ServerMsg.GameMoveState.class::isInstance);
    }

    private void startMatch(int count) {
        long loadingId = beginLoading(count);
        completeLoadingForAllPlayers(loadingId, 0);
    }

    private long beginLoading(int count) {
        joinPlayers(count);
        return requestStart();
    }

    private void joinPlayers(int count) {
        for (int index = 0; index < count; index++) {
            long sessionId = 100L * (index + 1);
            registerSession(sessionId);
            participantSessions.add(sessionId);
            sessionManager.receive(sessionId, new ClientMsg.Join("참가자" + index, 0));
        }
        dispatcherLoop.tick(LOADING_START_MILLIS);
    }

    private long requestStart() {
        for (long sessionId : participantSessions) {
            if (sessionId != 100) {
                sessionManager.receive(sessionId, new ClientMsg.Ready(true));
            }
        }
        sessionManager.receive(100, new ClientMsg.StartRequest());
        dispatcherLoop.tick(LOADING_START_MILLIS);
        return outgoing.get(100L).stream()
                .filter(ServerMsg.LoadGame.class::isInstance)
                .map(ServerMsg.LoadGame.class::cast)
                .findFirst()
                .orElseThrow()
                .loadingId();
    }

    private void completeLoadingForAllPlayers(long loadingId, long nowMillis) {
        for (long sessionId : participantSessions)
            sessionManager.receive(sessionId, new ClientMsg.LoadComplete(loadingId));
        dispatcherLoop.tick(nowMillis);
        ServerMsg.Start start = outgoing.get(100L).stream()
                .filter(ServerMsg.Start.class::isInstance)
                .map(ServerMsg.Start.class::cast)
                .findFirst()
                .orElseThrow();
        startingPlayerStates = start.players().stream()
                .map(player -> new GamePlayerState(player.id(), player.x(), player.y(), Direction.DOWN, 3, false))
                .toList();
    }

    private void registerSession(long sessionId) {
        Socket socket = new Socket();
        sockets.add(socket);
        List<ServerMsg> messages = new ArrayList<>();
        outgoing.put(sessionId, messages);
        sessionManager.register(sessionId, new Session(socket, sessionId, sessionManager) {
            @Override
            public void send(ServerMsg message) {
                messages.add(message);
            }

            @Override
            public void close() {}
        });
    }

    private List<GamePlayerState> latestPlayerStates() {
        return outgoing.get(100L).stream()
                .filter(ServerMsg.GameMoveState.class::isInstance)
                .map(ServerMsg.GameMoveState.class::cast)
                .reduce((previous, latest) -> latest)
                .map(ServerMsg.GameMoveState::players)
                .orElse(startingPlayerStates);
    }

    private DodgeArena.Position positionOf(int playerId) {
        GamePlayerState player = latestPlayerStates().stream()
                .filter(state -> state.id() == playerId)
                .findFirst()
                .orElseThrow();
        return new DodgeArena.Position(player.x(), player.y());
    }
}
