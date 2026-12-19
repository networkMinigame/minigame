package networkgame.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MessageCodec;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;
import networkgame.server.game.FixedIndexRandom;
import networkgame.server.session.Session;
import networkgame.server.session.SessionManager;
import networkgame.util.Utf8LineReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class GameMoveBroadcastTest {
    private static final Logger log = LoggerFactory.getLogger(GameMoveBroadcastTest.class);
    private static final long LOADING_START_MILLIS = -LoadingTiming.MIN_LOADING_MILLIS;
    private static final long EXPECTED_RESULT_DISPLAY_MILLIS = 5_000;
    private static final long DODGE_WAVE_INTERVAL_MILLIS = 3_000;
    private static final int WAVES_UNTIL_BOTH_PLAYERS_FALL = 3;
    private static final long RESULT_DISPLAY_END_AFTER_COLLISION =
            WAVES_UNTIL_BOTH_PLAYERS_FALL * DODGE_WAVE_INTERVAL_MILLIS + EXPECTED_RESULT_DISPLAY_MILLIS;

    private static final long RESULT_TICK_MILLIS = 33;
    private static final long RESULT_DISPLAY_END_AFTER_DEPARTURE = RESULT_TICK_MILLIS + EXPECTED_RESULT_DISPLAY_MILLIS;
    private static final long NEXT_RESULT_TICK_MILLIS = 66;

    private final SessionManager sessionManager = new SessionManager();
    private DispatcherLoop dispatcherLoop = new DispatcherLoop(sessionManager, FixedIndexRandom.pickingDodge());

    @Nested
    @DisplayName("강아지 상태 전송")
    class DogWaveBroadcast {
        private static final long FIRST_CHARGE_MILLIS = 1_000;
        // 가장 느린 강아지(초당 3칸)까지 퇴장하고 다음 웨이브가 나오기 전이다.
        private static final long ALL_DOGS_GONE_MILLIS = 2_800;

        @ParameterizedTest
        @ValueSource(ints = {2, 3, 4})
        @DisplayName("경기 참가자 모두에게 같은 강아지 상태를 보낸다")
        void sendsSameDogsToEveryParticipant(int playerCount) {
            // given
            List<List<ServerMsg>> responses = startGame(playerCount);

            // when
            dispatcherLoop.tick(33);
            dispatcherLoop.tick(FIRST_CHARGE_MILLIS + 500);
            dispatcherLoop.tick(ALL_DOGS_GONE_MILLIS);

            // then
            List<ServerMsg.DogWaveState> first = dogWaves(responses.getFirst());
            assertThat(first).hasSize(3);
            assertThat(first.get(1).dogs()).isNotEmpty();
            assertThat(first.getLast().dogs()).isEmpty();
            assertThat(responses)
                    .allSatisfy(recipient -> assertThat(dogWaves(recipient)).isEqualTo(first));
        }

        @Test
        @DisplayName("예고 중인 강아지는 WARNING 단계로 보낸다")
        void sendsWarningPhase() {
            // given
            List<ServerMsg> recipient = startGame(2).getFirst();

            // when
            dispatcherLoop.tick(33);

            // then
            assertThat(dogWaves(recipient))
                    .singleElement()
                    .satisfies(wave -> assertThat(wave.dogs())
                            .isNotEmpty()
                            .allMatch(dog -> dog.phase() == DogState.Phase.WARNING));
        }

        @Test
        @DisplayName("돌진 중인 강아지는 CHARGING 단계로 보낸다")
        void sendsChargingPhase() {
            // given
            List<ServerMsg> recipient = startGame(2).getFirst();

            // when
            dispatcherLoop.tick(FIRST_CHARGE_MILLIS);

            // then
            assertThat(dogWaves(recipient))
                    .singleElement()
                    .satisfies(wave -> assertThat(wave.dogs())
                            .isNotEmpty()
                            .allMatch(dog -> dog.phase() == DogState.Phase.CHARGING));
        }

        @Test
        @DisplayName("마지막 강아지가 사라지면 메시지를 생략하지 않고 빈 목록을 보낸다")
        void sendsEmptyListAfterLastDogLeaves() {
            // given
            List<ServerMsg> recipient = startGame(2).getFirst();
            dispatcherLoop.tick(33);
            recipient.clear();

            // when
            dispatcherLoop.tick(ALL_DOGS_GONE_MILLIS);

            // then
            assertThat(dogWaves(recipient)).containsExactly(new ServerMsg.DogWaveState(List.of()));
        }

        @Test
        @DisplayName("긴 지연 뒤에는 새 예고를 한 번만 보낸다")
        void skipsMissedDogBroadcasts() {
            // given
            List<ServerMsg> recipient = startGame(2).getFirst();

            // when
            dispatcherLoop.tick(6_000);

            // then
            assertThat(dogWaves(recipient))
                    .singleElement()
                    .satisfies(wave ->
                            assertThat(wave.dogs()).hasSize(3).allMatch(dog -> dog.phase() == DogState.Phase.WARNING));
        }

        @Test
        @DisplayName("지연된 전송 시점부터 33ms가 지나기 전에는 다시 보내지 않는다")
        void waitsForNextIntervalAfterDelay() {
            // given
            List<ServerMsg> recipient = startGame(2).getFirst();
            dispatcherLoop.tick(6_000);
            recipient.clear();

            // when
            dispatcherLoop.tick(6_032);

            // then
            assertThat(dogWaves(recipient)).isEmpty();
        }

        @Test
        @DisplayName("로비에서는 강아지 상태를 보내지 않는다")
        void skipsLobby() {
            // given
            List<List<ServerMsg>> responses = joinPlayers(2);

            // when
            dispatcherLoop.tick(33);

            // then
            assertThat(responses)
                    .allSatisfy(recipient -> assertThat(dogWaves(recipient)).isEmpty());
        }

        @Test
        @DisplayName("로딩 중에는 강아지 상태를 보내지 않는다")
        void skipsLoading() {
            // given
            List<List<ServerMsg>> responses = joinPlayers(2);
            requestStartAndReadLoadingId(responses.getFirst(), responses.size());

            // when
            dispatcherLoop.tick(33);

            // then
            assertThat(responses)
                    .allSatisfy(recipient -> assertThat(dogWaves(recipient)).isEmpty());
        }

        @Test
        @DisplayName("JOIN하지 않은 연결에는 강아지 상태를 보내지 않는다")
        void excludesUnjoinedConnection() {
            // given
            List<ServerMsg> unjoined = registerSession(900);
            startGame(2);

            // when
            dispatcherLoop.tick(33);

            // then
            assertThat(dogWaves(unjoined)).isEmpty();
        }

        @Test
        @DisplayName("같은 tick에 퇴장한 참가자를 제외하고 강아지 상태를 보낸다")
        void excludesDepartedSession() {
            // given
            List<List<ServerMsg>> responses = startGame(3);
            sessionManager.leave(101);

            // when
            dispatcherLoop.tick(33);

            // then
            assertThat(dogWaves(responses.get(1))).isEmpty();
            assertThat(dogWaves(responses.getFirst())).hasSize(1);
        }

        @Test
        @DisplayName("같은 tick에 응답 시간이 초과된 참가자를 제외하고 강아지 상태를 보낸다")
        void excludesTimedOutSession() {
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
        }

        private static List<ServerMsg.DogWaveState> dogWaves(List<ServerMsg> responses) {
            return responses.stream()
                    .filter(ServerMsg.DogWaveState.class::isInstance)
                    .map(ServerMsg.DogWaveState.class::cast)
                    .toList();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("경기 참가자 모두에게 본인을 포함한 같은 이동 상태를 보낸다")
    void sendsSameStateToEveryParticipant(int playerCount) {
        // given
        List<List<ServerMsg>> responses = startGame(playerCount);
        ServerMsg.Start start = startMessage(responses.getFirst());
        List<GamePlayerState> initialStates = start.players().stream()
                .map(player -> playerAtStartPosition(player, 3, false))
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
                        new GamePlayerState(0, 1.566, 1.5, Direction.RIGHT, 3, false),
                        new GamePlayerState(1, 3.5, 3.5, Direction.DOWN, 3, false))));
    }

    @Test
    @DisplayName("경기 중 퇴장한 참가자의 탈락을 기록하고 상태 목록에서 제외한다")
    void recordsDepartureAndExcludesPlayerFromState() {
        // given
        List<List<ServerMsg>> responses = startGame(3);
        sessionManager.leave(101);

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(gameMoveStates(responses.getFirst()))
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
        assertThat(dispatcherLoop.eliminationTimesOfPlayingDodge())
                .containsOnlyKeys(1)
                .containsEntry(1, 33L);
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
    @DisplayName("타임아웃된 참가자의 탈락을 기록하고 상태 목록과 수신 대상에서 제외한다")
    void recordsTimeoutAndExcludesPlayerBeforeBroadcast() {
        // given
        List<List<ServerMsg>> responses = startGame(3);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        sessionManager.receive(102, new ClientMsg.Pong(0));
        dispatcherLoop.tick(9_000);
        responses.forEach(List::clear);

        // when
        dispatcherLoop.tick(10_000);

        // then
        assertThat(gameMoveStates(responses.getFirst()))
                .singleElement()
                .satisfies(serverMsg -> assertThat(serverMsg.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0, 2));
        assertThat(gameMoveStates(responses.get(1))).isEmpty();
        assertThat(dispatcherLoop.eliminationTimesOfPlayingDodge())
                .containsOnlyKeys(1)
                .containsEntry(1, 10_000L);
    }

    @Test
    @DisplayName("전송이 지연되어도 참가자 모두에게 ID별 최신 목숨과 무적 여부를 한 번씩만 보낸다")
    void broadcastsLatestHealthToAllPlayersAfterDelay() {
        // given
        List<List<ServerMsg>> responses = startGame(2);
        List<GamePlayerInfo> players = startMessage(responses.getFirst()).players();
        GamePlayerInfo player0 = players.get(0);
        GamePlayerInfo player1 = players.get(1);

        // 고정 시드에서 1번이 먼저 맞고, 1번의 무적이 끝날 때까지 0번도 맞는다.
        ServerMsg.GameMoveState afterFirstHit = new ServerMsg.GameMoveState(
                List.of(playerAtStartPosition(player0, 3, false), playerAtStartPosition(player1, 2, true)));
        ServerMsg.GameMoveState afterSecondHit = new ServerMsg.GameMoveState(
                List.of(playerAtStartPosition(player0, 2, true), playerAtStartPosition(player1, 2, false)));

        // when
        dispatcherLoop.tick(1500);
        // 1번이 피격된 1500ms에서 정확히 1초 뒤에는 무적이 끝난 상태를 전송한다.
        dispatcherLoop.tick(2500);

        // then
        for (List<ServerMsg> recipient : responses) {
            assertThat(gameMoveStates(recipient)).containsExactly(afterFirstHit, afterSecondHit);
        }
    }

    private static GamePlayerState playerAtStartPosition(GamePlayerInfo player, int lives, boolean invulnerable) {
        return new GamePlayerState(player.id(), player.x(), player.y(), Direction.DOWN, lives, invulnerable);
    }

    @Test
    @DisplayName("경과 시간과 관계없이 두 명이면 계속 진행하고 한 명이 남으면 한 번만 종료한다")
    void finishesWithOneSurvivorAfterMoreThanSixtySeconds() {
        // given
        List<List<ServerMsg>> responses = startGame(2);
        sessionManager.receive(100, new ClientMsg.Pong(0));
        sessionManager.receive(101, new ClientMsg.Pong(0));
        dispatcherLoop.tick(61_000);
        List<ServerMsg> remaining = responses.getFirst();
        assertThat(dispatcherLoop.dodgeOutcome()).isEmpty();
        assertThat(gameMoveStates(remaining)).hasSize(1);
        remaining.clear();

        // when
        sessionManager.leave(101);
        dispatcherLoop.tick(61_001);

        // then
        DodgeMatch.Outcome outcome = dispatcherLoop.dodgeOutcome().orElseThrow();
        assertThat(outcome.reason()).isEqualTo(DodgeMatch.FinishReason.LAST_SURVIVOR);
        assertThat(outcome.winnerId()).hasValue(0);
        assertThat(gameMoveStates(remaining))
                .singleElement()
                .satisfies(state -> assertThat(state.players())
                        .extracting(GamePlayerState::id)
                        .containsExactly(0));
        List<ServerMsg.GameResult> results = remaining.stream()
                .filter(ServerMsg.GameResult.class::isInstance)
                .map(ServerMsg.GameResult.class::cast)
                .toList();
        assertThat(results).hasSize(1);
        assertThat(results.getFirst().standings())
                .filteredOn(standing -> standing.rank() == 1)
                .extracting(GameStanding::playerId)
                .containsExactly(0);

        // 이후 입력과 갱신이 들어와도 최종 상태를 다시 전송하지 않는다.
        remaining.clear();
        sessionManager.receive(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        dispatcherLoop.tick(61_100);
        assertThat(gameMoveStates(remaining)).isEmpty();
        assertThat(dispatcherLoop.dodgeOutcome()).contains(outcome);
    }

    @Test
    @DisplayName("같은 주기에 전원이 퇴장하면 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenEveryoneLeavesInOneTick() {
        // given
        startGame(2);
        sessionManager.leave(100);
        sessionManager.leave(101);

        // when
        dispatcherLoop.tick(33);

        // then
        assertThat(dispatcherLoop.dodgeOutcome()).isEmpty();
        assertNewPlayerCanJoin(34);
    }

    @Test
    @DisplayName("결과 단계에서 마지막 참가자가 나가도 경기 상태를 정리하고 새 참가자를 받는다")
    void returnsToLobbyWhenWinnerLeavesResultPhase() {
        // given
        startGame(2);
        sessionManager.leave(101);
        dispatcherLoop.tick(33);
        assertThat(dispatcherLoop.dodgeOutcome().orElseThrow().winnerId()).hasValue(0);

        // when
        sessionManager.leave(100);
        dispatcherLoop.tick(66);

        // then
        assertThat(dispatcherLoop.dodgeOutcome()).isEmpty();
        assertNewPlayerCanJoin(67);
    }

    private void assertNewPlayerCanJoin(long nowMillis) {
        List<ServerMsg> newPlayer = registerSession(900);
        sessionManager.receive(900, new ClientMsg.Join("새참가자", 0));
        dispatcherLoop.tick(nowMillis);
        assertThat(newPlayer).filteredOn(ServerMsg.Welcome.class::isInstance).hasSize(1);
    }

    @Test
    @DisplayName("경기가 종료된 뒤 서버 주기가 다시 돌아도 결과는 한 번만 전송한다")
    void sendsFinalResultOnlyOnce() {
        // given
        List<List<ServerMsg>> responses = startGame(3);
        queueTwoDepartures();

        // when
        dispatcherLoop.tick(RESULT_TICK_MILLIS);
        dispatcherLoop.tick(NEXT_RESULT_TICK_MILLIS);

        // then
        assertThat(responses.getFirst())
                .filteredOn(ServerMsg.GameResult.class::isInstance)
                .hasSize(1);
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
    @DisplayName("동시에 탈락한 두 클라이언트가 각자 TCP로 같은 공동 순위를 한 번만 받는다")
    void sendsSameFinalResultOnceToBothClients() throws IOException {
        // given
        dispatcherLoop = new DispatcherLoop(sessionManager, diceForDownwardWavesThroughBothPlayers());
        startGame(2);
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket listener = new ServerSocket(0, 2, loopback);
                Socket first = new Socket(loopback, listener.getLocalPort());
                Socket second = new Socket(loopback, listener.getLocalPort())) {
            first.setSoTimeout(3_000);
            second.setSoTimeout(3_000);
            try {
                // 경기 준비는 테스트 세션으로 끝내고 결과 전송은 실제 Writer와 TCP 연결로 검증한다.
                new Session(listener.accept(), 100, sessionManager).start();
                new Session(listener.accept(), 101, sessionManager).start();

                // when
                advanceWavesUntilBothPlayersFall();
                dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_COLLISION);

                // then
                ServerMsg.GameResult expected = new ServerMsg.GameResult(
                        MiniGameType.DODGE,
                        List.of(new GameStanding(0, "참가자0", 0, 2), new GameStanding(1, "참가자1", 1, 2)));
                List<ServerMsg.GameResult> firstResults = readResultsBeforeNextGame(first);
                List<ServerMsg.GameResult> secondResults = readResultsBeforeNextGame(second);
                log.info("QA 클라이언트 결과 수신 sessionId=100 count={} results={}", firstResults.size(), firstResults);
                log.info("QA 클라이언트 결과 수신 sessionId=101 count={} results={}", secondResults.size(), secondResults);
                assertThat(firstResults).containsExactly(expected);
                assertThat(secondResults).containsExactly(expected);
            } finally {
                sessionManager.closeAll();
            }
        }
    }

    private static List<ServerMsg.GameResult> readResultsBeforeNextGame(Socket client) throws IOException {
        Utf8LineReader input = new Utf8LineReader(client.getInputStream());
        List<ServerMsg.GameResult> results = new ArrayList<>();
        // 같은 전송 큐에 뒤이어 들어온 LOAD_GAME까지 읽어 결과 메시지의 중복을 확인한다.
        for (String line = input.readLine(); line != null; line = input.readLine()) {
            switch (MessageCodec.decodeServer(line)) {
                case ServerMsg.GameResult result -> results.add(result);
                case ServerMsg.LoadGame next -> {
                    return results;
                }
                default -> {}
            }
        }
        throw new IOException("다음 경기 로딩을 받기 전에 연결이 종료됐다.");
    }

    @Test
    @DisplayName("결과 표시 5초가 지나기 전에는 다음 경기를 로딩하지 않는다")
    void waitsBeforeLoadingNextGame() {
        // given
        List<List<ServerMsg>> responses = finishDodgeWithBothPlayersConnected();

        // when
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_COLLISION - 1);

        // then
        for (List<ServerMsg> received : responses) {
            assertThat(received).noneMatch(ServerMsg.LoadGame.class::isInstance);
        }
    }

    @Test
    @DisplayName("결과 표시 시간이 지나면 각 참가자에게 열차 경기 로딩을 한 번만 요청한다")
    void loadsRemainingGameOnce() {
        // given
        List<List<ServerMsg>> responses = finishDodgeWithBothPlayersConnected();

        // when
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_COLLISION);
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_COLLISION + 1);

        // then
        for (List<ServerMsg> received : responses) {
            assertThat(received)
                    .filteredOn(ServerMsg.LoadGame.class::isInstance)
                    .containsExactly(new ServerMsg.LoadGame(2, MiniGameType.TRAIN));
        }
    }

    @Test
    @DisplayName("다음 경기는 모든 참가자가 로딩을 마친 뒤 시작한다")
    void startsNextGameAfterAllPlayersFinishLoading() {
        // given
        List<List<ServerMsg>> responses = finishDodgeWithBothPlayersConnected();
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_COLLISION);
        long canStartAt = RESULT_DISPLAY_END_AFTER_COLLISION + LoadingTiming.MIN_LOADING_MILLIS;
        long loadingId = readLoadingId(responses.getFirst());
        sessionManager.receive(100, new ClientMsg.LoadComplete(loadingId));

        // when
        dispatcherLoop.tick(canStartAt);

        // then
        assertThat(responses.getFirst()).noneMatch(ServerMsg.Start.class::isInstance);

        // when
        sessionManager.receive(101, new ClientMsg.LoadComplete(loadingId));
        dispatcherLoop.tick(canStartAt + 1);

        // then
        for (List<ServerMsg> received : responses) {
            assertThat(received).filteredOn(ServerMsg.Start.class::isInstance).hasSize(1);
        }
    }

    @Test
    @DisplayName("다음 경기를 시작할 수 없으면 5초 뒤 남은 참가자 명단을 보내 로비로 복귀시킨다")
    void returnsRemainingPlayerToLobbyAfterResultDelay() {
        // given
        List<ServerMsg> remaining = finishDodgeAfterGuestLeaves();

        // when
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE - 1);

        // then
        assertThat(remaining).noneMatch(ServerMsg.LobbyReturned.class::isInstance);

        // when
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE + 1);

        // then
        assertThat(remaining)
                .filteredOn(ServerMsg.LobbyReturned.class::isInstance)
                .singleElement()
                .isInstanceOfSatisfying(
                        ServerMsg.LobbyReturned.class,
                        returned -> assertThat(returned.players())
                                .extracting(player -> player.id())
                                .containsExactly(0));
    }

    @Test
    @DisplayName("남은 인원으로 시작할 수 있는 미진행 경기가 없으면 로딩을 요청하지 않는다")
    void skipsLoadingWhenNoRemainingGameCanStart() {
        // given
        List<ServerMsg> remaining = finishDodgeAfterGuestLeaves();

        // when
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        // then
        assertThat(remaining).noneMatch(ServerMsg.LoadGame.class::isInstance);
    }

    @Test
    @DisplayName("결과 뒤 로비로 복귀하면 새 참가자가 입장할 수 있다")
    void acceptsNewPlayerAfterReturningToLobby() {
        // given
        finishDodgeAfterGuestLeaves();
        dispatcherLoop.tick(RESULT_DISPLAY_END_AFTER_DEPARTURE);

        assertNewPlayerCanJoin(RESULT_DISPLAY_END_AFTER_DEPARTURE + 1);
    }

    private List<List<ServerMsg>> finishDodgeWithBothPlayersConnected() {
        dispatcherLoop = new DispatcherLoop(sessionManager, diceForDownwardWavesThroughBothPlayers());
        List<List<ServerMsg>> responses = startGame(2);
        advanceWavesUntilBothPlayersFall();
        responses.forEach(List::clear);
        return responses;
    }

    private void advanceWavesUntilBothPlayersFall() {
        for (int wave = 1; wave <= WAVES_UNTIL_BOTH_PLAYERS_FALL; wave++) {
            sessionManager.receive(100, new ClientMsg.Pong(0));
            sessionManager.receive(101, new ClientMsg.Pong(0));
            dispatcherLoop.tick(wave * DODGE_WAVE_INTERVAL_MILLIS);
        }
    }

    private List<ServerMsg> finishDodgeAfterGuestLeaves() {
        List<ServerMsg> remaining = startGame(2).getFirst();
        sessionManager.leave(101);
        dispatcherLoop.tick(RESULT_TICK_MILLIS);
        remaining.clear();
        return remaining;
    }

    /** 돌진 피하기를 선택한 뒤 매 웨이브를 두 시작 위치가 있는 1번과 3번 열로 보낸다. */
    private static Random diceForDownwardWavesThroughBothPlayers() {
        int gameSelectionDraws = 1;
        int laneAndSpeedDrawsPerDog = 2;
        int dogsPerWave = 3;
        int drawsPerWave = 1 + dogsPerWave * laneAndSpeedDrawsPerDog;
        // 마지막 충돌을 처리하는 tick에서도 다음 웨이브 하나를 생성한다.
        int scriptedWaves = WAVES_UNTIL_BOTH_PLAYERS_FALL + 1;
        return new Random(0) {
            private int draw;

            @Override
            public int nextInt(int bound) {
                int waveDraw = draw++ - gameSelectionDraws;
                if (waveDraw < 0) return 0;
                if (waveDraw >= scriptedWaves * drawsPerWave) return super.nextInt(bound);
                return switch (waveDraw % drawsPerWave) {
                    case 0, 3 -> 2;
                    case 1 -> 1;
                    default -> 0;
                };
            }
        };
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
