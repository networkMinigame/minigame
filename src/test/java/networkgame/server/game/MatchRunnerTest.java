package networkgame.server.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.SequencedMap;
import java.util.Set;
import networkgame.game.dodge.DodgeMatch;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.PlayerPassengers;
import networkgame.protocol.ServerMsg;
import networkgame.server.session.Outbound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MatchRunnerTest {
    private final SequencedMap<Long, PlayerInfo> joined = new LinkedHashMap<>();
    private GameManager manager = new GameManager(FixedIndexRandom.pickingDodge());
    private MatchRunner match = new MatchRunner(manager, joined);

    private List<Long> sessions() {
        return List.copyOf(joined.keySet());
    }

    private List<Outbound> load(int count) {
        for (int id = 0; id < count; id++) {
            joined.put(100L + id, new PlayerInfo(id, "참가자" + id, id, 836, 470, Direction.DOWN));
        }
        return match.tryStartGame(100, -LoadingTiming.MIN_LOADING_MILLIS);
    }

    private List<Outbound> start(int count) {
        load(count);
        sessions().forEach(id -> manager.completeLoading(id, 1));
        return match.startLoadedGame(0);
    }

    private List<Outbound> statesAt(long nowMillis) {
        match.updateCurrentGame(nowMillis);
        return match.gameStatesIfDue(nowMillis);
    }

    private static ServerMsg message(Outbound outbound) {
        return ((Outbound.Send) outbound).message();
    }

    private List<GamePlayerState> playersAt(long nowMillis) {
        return ((ServerMsg.GameMoveState) message(statesAt(nowMillis).getFirst())).players();
    }

    @Nested
    @DisplayName("로딩과 시작")
    class Loading {
        @Test
        @DisplayName("전원 완료 후 최소 시간이 지난 시점에 한 번만 START를 보낸다")
        void startsOnce() {
            // given
            assertThat(load(2))
                    .containsExactly(new Outbound.Send(sessions(), new ServerMsg.LoadGame(1, MiniGameType.DODGE)));
            manager.completeLoading(100, 1);
            assertThat(match.startLoadedGame(-2)).isEmpty();
            manager.completeLoading(101, 1);
            assertThat(match.startLoadedGame(-1)).isEmpty();

            // when
            List<Outbound> start = match.startLoadedGame(0);

            // then
            assertThat(start)
                    .containsExactly(new Outbound.Send(
                            sessions(),
                            new ServerMsg.Start(manager.currentGame().startingPlayers())));
            assertThat(match.startLoadedGame(1)).isEmpty();
        }

        @Test
        @DisplayName("로딩 시작 10초에 전원에게 취소를 알리고 상태 전송을 멈춘다")
        void cancelsAtDeadline() {
            // given
            assertThat(statesAt(-3000)).isEmpty();
            load(2);
            long deadline = 10_000 - LoadingTiming.MIN_LOADING_MILLIS;
            assertThat(statesAt(0)).isEmpty();
            assertThat(match.cancelTimedOutLoading(deadline - 1)).isEmpty();

            // when
            List<Outbound> cancelled = match.cancelTimedOutLoading(deadline);

            // then
            assertThat(cancelled).containsExactly(new Outbound.Send(sessions(), new ServerMsg.LoadingCancelled(1)));
            assertThat(match.startLoadedGame(deadline)).isEmpty();
            assertThat(statesAt(deadline)).isEmpty();
        }

        @Test
        @DisplayName("전원 완료 후 시작 직전에 명단에서 빠진 참가자가 있으면 로딩을 취소한다")
        void cancelsIfMissing() {
            // given
            load(2);
            sessions().forEach(id -> manager.completeLoading(id, 1));
            joined.remove(101L);

            // when
            List<Outbound> cancelled = match.startLoadedGame(0);

            // then
            assertThat(cancelled).containsExactly(Outbound.Send.to(100, new ServerMsg.LoadingCancelled(1)));
        }

        @ParameterizedTest
        @ValueSource(ints = {2, 3, 4})
        @DisplayName("열차는 START 직후에만 전원에게 시작 순서대로 승객을 보낸다")
        void sendsTrainPassengersOnce(int count) {
            // given
            manager = new GameManager(FixedIndexRandom.pickingTrain());
            match = new MatchRunner(manager, joined);

            // when
            List<Outbound> messages = start(count);

            // then
            assertThat(messages).hasSize(2);
            ServerMsg.Start start = (ServerMsg.Start) message(messages.getFirst());
            ServerMsg.TrainPassengers passengers = (ServerMsg.TrainPassengers) message(messages.getLast());
            assertThat(messages)
                    .containsExactly(new Outbound.Send(sessions(), start), new Outbound.Send(sessions(), passengers));
            assertThat(passengers.players())
                    .extracting(PlayerPassengers::playerId)
                    .containsExactlyElementsOf(
                            start.players().stream().map(GamePlayerInfo::id).toList());
            assertThat(statesAt(33))
                    .singleElement()
                    .satisfies(send -> assertThat(message(send)).isInstanceOf(ServerMsg.GameMoveState.class));
            assertThat(statesAt(66)).hasSize(1);
        }
    }

    @Nested
    @DisplayName("경기 상태")
    class States {
        @ParameterizedTest
        @ValueSource(ints = {2, 3, 4})
        @DisplayName("33ms마다 전원에게 이동 상태를 먼저 보내고 강아지 상태를 보낸다")
        void sendsBothStatesInOrder(int count) {
            // given
            ServerMsg.Start start = (ServerMsg.Start) message(start(count).getFirst());
            assertThat(statesAt(32)).isEmpty();

            // when
            List<Outbound> states = statesAt(33);

            // then
            List<GamePlayerState> players = start.players().stream()
                    .map(p -> playerAtStartPosition(p, 3, false))
                    .toList();
            assertThat(states).hasSize(2);
            assertThat(states.getFirst())
                    .isEqualTo(new Outbound.Send(sessions(), new ServerMsg.GameMoveState(players)));
            ServerMsg.DogWaveState wave = (ServerMsg.DogWaveState) message(states.getLast());
            assertThat(states.getLast()).isEqualTo(new Outbound.Send(sessions(), wave));
            assertThat(wave.dogs()).isNotEmpty().allMatch(dog -> dog.phase() == DogState.Phase.WARNING);
            assertThat(statesAt(33)).isEmpty();
            assertThat(statesAt(66)).hasSize(2);
        }

        @Test
        @DisplayName("돌진 시작을 알리고 마지막 강아지가 사라지면 빈 목록을 보낸다")
        void sendsChargingAndEmptyWaves() {
            // given
            start(2);

            // when
            ServerMsg.DogWaveState charging =
                    (ServerMsg.DogWaveState) message(statesAt(1000).getLast());
            List<Outbound> empty = statesAt(2800);

            // then
            assertThat(charging.dogs()).isNotEmpty().allMatch(dog -> dog.phase() == DogState.Phase.CHARGING);
            assertThat(empty.getLast()).isEqualTo(new Outbound.Send(sessions(), new ServerMsg.DogWaveState(List.of())));
        }

        @Test
        @DisplayName("지연된 주기는 최신 이동과 새 예고를 한 번만 보내고 그때부터 다시 33ms를 센다")
        void skipsMissedIntervals() {
            // given
            start(2);

            // when
            List<Outbound> states = statesAt(6000);

            // then
            assertThat(states).hasSize(2);
            ServerMsg.DogWaveState wave = (ServerMsg.DogWaveState) message(states.getLast());
            assertThat(wave.dogs()).hasSize(3).allMatch(dog -> dog.phase() == DogState.Phase.WARNING);
            assertThat(statesAt(6032)).isEmpty();
            assertThat(statesAt(6033)).hasSize(2);
        }

        @Test
        @DisplayName("지연된 전송에도 참가자별 최신 목숨과 무적 여부를 한 번씩만 보낸다")
        void reportsHealth() {
            // given
            ServerMsg.Start start = (ServerMsg.Start) message(start(2).getFirst());
            GamePlayerInfo first = start.players().getFirst();
            GamePlayerInfo second = start.players().getLast();

            // when
            List<GamePlayerState> firstHit = playersAt(1500);
            List<GamePlayerState> secondHit = playersAt(2500);

            // then
            assertThat(firstHit)
                    .containsExactly(playerAtStartPosition(first, 3, false), playerAtStartPosition(second, 2, true));
            assertThat(secondHit)
                    .containsExactly(playerAtStartPosition(first, 2, true), playerAtStartPosition(second, 2, false));
        }
    }

    private static GamePlayerState playerAtStartPosition(GamePlayerInfo player, int lives, boolean invulnerable) {
        return new GamePlayerState(player.id(), player.x(), player.y(), Direction.DOWN, lives, invulnerable);
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("세션에 해당하는 참가자만 움직이고 같은 시각의 갱신과 미입장자의 입력은 무시한다")
    void routesMovement(int count) {
        // given
        start(count);
        List<GamePlayerState> before = manager.playingGame().playerMoveStates();
        ClientMsg.GameMoveInput up = new ClientMsg.GameMoveInput(Set.of(Direction.UP));
        match.forwardMoveInputToGame(900, up);
        match.forwardMoveInputToGame(100 + count - 1, up);

        // when
        match.updateCurrentGame(500);
        List<GamePlayerState> after = playersAt(500);

        // then
        assertThat(after.subList(0, count - 1)).isEqualTo(before.subList(0, count - 1));
        assertThat(after.getLast().y()).isCloseTo(before.getLast().y() - 1, offset(0.000001));
    }

    @Test
    @DisplayName("로딩 대기 시간은 이동에 포함하지 않고 방향키를 놓으면 멈춘다")
    void startsClockOnStartAndStopsOnRelease() {
        // given
        load(2);
        sessions().forEach(id -> manager.completeLoading(id, 1));
        match.startLoadedGame(4000);
        match.forwardMoveInputToGame(100, new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        GamePlayerState moving = playersAt(4500).getFirst();

        // when
        match.forwardMoveInputToGame(100, new ClientMsg.GameMoveInput(Set.of()));
        GamePlayerState stopped = playersAt(5000).getFirst();

        // then
        assertThat(moving.x()).isEqualTo(2.5);
        assertThat(stopped.x()).isEqualTo(moving.x());
    }

    @ParameterizedTest
    @ValueSource(longs = {33, 10_000})
    @DisplayName("퇴장 시각을 탈락 기록에 남기고 이동·강아지 상태 수신자와 이동 목록에서 뺀다")
    void excludesDepartedPlayer(long nowMillis) {
        // given
        start(3);
        if (nowMillis == 10_000) match.updateCurrentGame(9000);
        match.updateCurrentGame(nowMillis);
        joined.remove(101L);

        // when
        match.participantLeft(101, 1);
        List<Outbound> states = match.gameStatesIfDue(nowMillis);

        // then
        DodgeMatch dodge = (DodgeMatch) manager.playingGame();
        assertThat(dodge.eliminationTimes()).containsOnlyKeys(1).containsEntry(1, nowMillis);
        assertThat(states)
                .hasSize(2)
                .allSatisfy(
                        send -> assertThat(((Outbound.Send) send).sessionIds()).containsExactly(100L, 102L));
        ServerMsg.GameMoveState moves = (ServerMsg.GameMoveState) message(states.getFirst());
        assertThat(moves.players()).extracting(GamePlayerState::id).containsExactly(0, 2);
    }

    @Test
    @DisplayName("두 명이면 60초 뒤에도 진행하고 한 명이 남으면 최종 이동과 순위를 한 번만 보낸다")
    void sendsFinalStateThenResult() {
        // given
        start(2);
        match.updateCurrentGame(61_000);
        assertThat(match.finishIfReady(61_000)).isEmpty();
        assertThat(match.gameStatesIfDue(61_000)).hasSize(2);
        match.updateCurrentGame(61_001);
        joined.remove(101L);
        match.participantLeft(101, 1);

        // when
        List<Outbound> finished = match.finishIfReady(61_001);

        // then
        DodgeMatch dodge = (DodgeMatch) manager.currentGame();
        DodgeMatch.Outcome outcome = dodge.outcome().orElseThrow();
        assertThat(outcome.reason()).isEqualTo(DodgeMatch.FinishReason.LAST_SURVIVOR);
        assertThat(outcome.winnerId()).hasValue(0);
        assertThat(finished).hasSize(2);
        ServerMsg.GameMoveState moves = (ServerMsg.GameMoveState) message(finished.getFirst());
        assertThat(moves.players()).extracting(GamePlayerState::id).containsExactly(0);
        ServerMsg.GameResult result = (ServerMsg.GameResult) message(finished.getLast());
        assertThat(result.standings())
                .filteredOn(s -> s.rank() == 1)
                .extracting(GameStanding::playerId)
                .containsExactly(0);
        assertThat(finished).containsExactly(Outbound.Send.to(100, moves), Outbound.Send.to(100, result));
        assertThat(match.finishIfReady(61_100)).isEmpty();
        assertThat(statesAt(61_100)).isEmpty();
    }

    @Test
    @DisplayName("결과 표시 5초가 지나면 남은 인원으로 시작할 경기가 없을 때 로비로 한 번만 복귀한다")
    void returnsToLobby() {
        // given
        start(2);
        joined.remove(101L);
        match.participantLeft(101, 1);
        match.finishIfReady(33);
        assertThat(match.advanceAfterResultIfDue(5032)).isEmpty();

        // when
        List<Outbound> returned = match.advanceAfterResultIfDue(5033);

        // then
        assertThat(returned)
                .containsExactly(Outbound.Send.to(100, new ServerMsg.LobbyReturned(List.of(joined.get(100L)))));
        assertThat(match.advanceAfterResultIfDue(5034)).isEmpty();
    }

    private static final int WAVES_UNTIL_BOTH_PLAYERS_FALL = 3;

    @Test
    @DisplayName("결과 표시 뒤 열차를 한 번만 로딩하고 전원이 완료하면 시작한다")
    void loadsNextGame() {
        // given
        manager = new GameManager(diceForDownwardWavesThroughBothPlayers());
        match = new MatchRunner(manager, joined);
        start(2);
        for (int wave = 1; wave <= WAVES_UNTIL_BOTH_PLAYERS_FALL; wave++) {
            match.updateCurrentGame(wave * 3000L);
            match.finishIfReady(wave * 3000L);
        }
        assertThat(match.advanceAfterResultIfDue(13_999)).isEmpty();

        // when
        List<Outbound> next = match.advanceAfterResultIfDue(14_000);

        // then
        assertThat(next).containsExactly(new Outbound.Send(sessions(), new ServerMsg.LoadGame(2, MiniGameType.TRAIN)));
        assertThat(match.advanceAfterResultIfDue(14_001)).isEmpty();
        manager.completeLoading(100, 2);
        assertThat(match.startLoadedGame(16_000)).isEmpty();
        manager.completeLoading(101, 2);
        assertThat(message(match.startLoadedGame(16_001).getFirst())).isInstanceOf(ServerMsg.Start.class);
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
}
