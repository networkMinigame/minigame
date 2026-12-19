package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.passenger.Passenger;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PassengerState;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.PlayerPassengers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainMatchTest {
    private static final PlayerInfo MOCHA = new PlayerInfo(3, "모카", 0, 836, 470, Direction.DOWN);
    private static final PlayerInfo CLOUD = new PlayerInfo(8, "구름", 2, 956, 470, Direction.LEFT);
    private static final PlayerInfo RIVER = new PlayerInfo(11, "강물", 3, 700, 470, Direction.UP);
    private static final PlayerInfo PEACH = new PlayerInfo(12, "복숭아", 4, 600, 470, Direction.RIGHT);

    @Test
    @DisplayName("참가자는 입력 순서대로 첫 화면 가운데에서 오른쪽을 보고 시작한다")
    void placesParticipantsAtStart() {
        // given
        List<PlayerInfo> players = List.of(MOCHA, CLOUD);

        // when
        TrainMatch match = new TrainMatch(players, new SplittableRandom(1));

        // then
        assertThat(match.participants())
                .containsExactly(
                        new TrainMatch.Participant(3, "모카", 0, TrainCarriage.START, Direction.RIGHT),
                        new TrainMatch.Participant(8, "구름", 2, TrainCarriage.START, Direction.RIGHT));
    }

    @Test
    @DisplayName("이동 상태 조회는 참가자의 시작 위치와 방향을 돌려준다")
    void reportsStartAsMoveState() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));

        // when
        List<GamePlayerState> states = match.playerMoveStates();

        // then
        TrainCarriage.FootPosition start = TrainCarriage.START;
        assertThat(states)
                .containsExactly(
                        new GamePlayerState(3, start.x(), start.y(), Direction.RIGHT),
                        new GamePlayerState(8, start.x(), start.y(), Direction.RIGHT));
    }

    @Test
    @DisplayName("시작 정보는 참가자의 이름·캐릭터와 시작 위치를 담는다")
    void reportsStartAsStartingPlayers() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));

        // when
        List<GamePlayerInfo> startingPlayers = match.startingPlayers();

        // then
        TrainCarriage.FootPosition start = TrainCarriage.START;
        assertThat(startingPlayers)
                .containsExactly(
                        new GamePlayerInfo(3, "모카", 0, start.x(), start.y()),
                        new GamePlayerInfo(8, "구름", 2, start.x(), start.y()));
    }

    @Test
    @DisplayName("같은 시드로 만든 경기는 승객 배치가 같다")
    void samePassengersForSameSeed() {
        // given
        List<PlayerInfo> players = List.of(MOCHA, CLOUD);

        // when
        TrainMatch first = new TrainMatch(players, new SplittableRandom(99));
        TrainMatch second = new TrainMatch(players, new SplittableRandom(99));

        // then
        assertThat(first.passengersOf(3)).isNotEmpty().isEqualTo(second.passengersOf(3));
        assertThat(first.passengersOf(8)).isEqualTo(second.passengersOf(8));
    }

    @Test
    @DisplayName("모든 참가자의 승객 수는 정답 승객 수와 같다")
    void everyParticipantHasSamePassengerCount() {
        // given
        List<PlayerInfo> players = List.of(MOCHA, CLOUD, RIVER, PEACH);

        // when
        TrainMatch match = new TrainMatch(players, new SplittableRandom(5));

        // then
        assertThat(players)
                .allSatisfy(
                        player -> assertThat(match.passengersOf(player.id())).hasSize(match.passengerCount()));
    }

    @Test
    @DisplayName("참가자마다 승객 배치가 다르다")
    void placesPassengersDifferentlyForEachParticipant() {
        // given
        List<PlayerInfo> players = List.of(MOCHA, CLOUD, RIVER, PEACH);

        // when
        TrainMatch match = new TrainMatch(players, new SplittableRandom(5));

        // then
        List<List<Passenger>> placements =
                players.stream().map(player -> match.passengersOf(player.id())).toList();
        assertThat(placements).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("참가자가 아닌 플레이어의 승객은 조회할 수 없다")
    void rejectsPassengersOfNonParticipant() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));

        // when
        Throwable thrown = catchThrowable(() -> match.passengersOf(99));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("메시지에 실을 승객 배치는 참가자 순서대로 담는다")
    void reportsPlayerPassengersInParticipantOrder() {
        // given
        TrainMatch match = new TrainMatch(List.of(CLOUD, MOCHA, RIVER), new SplittableRandom(1));

        // when
        List<PlayerPassengers> playerPassengers = match.playerPassengers();

        // then
        assertThat(playerPassengers).extracting(PlayerPassengers::playerId).containsExactly(8, 3, 11);
    }

    @Test
    @DisplayName("메시지에 실을 승객은 경기 승객의 번호·생김새·발 위치·깊이·방향을 그대로 담는다")
    void convertsPassengersToMessageValues() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));
        Passenger passenger = match.passengersOf(3).getFirst();

        // when
        PassengerState passengerState = match.passengerStatesOf(3).getFirst();

        // then
        assertThat(passengerState)
                .isEqualTo(new PassengerState(
                        passenger.id(),
                        passenger.appearance(),
                        passenger.footPosition().x(),
                        passenger.footPosition().y(),
                        passenger.depthY(),
                        passenger.facingDirection()));
    }

    @Test
    @DisplayName("참가자가 1명이면 경기를 만들지 않는다")
    void rejectsSinglePlayer() {
        // given
        List<PlayerInfo> players = List.of(MOCHA);

        // when
        Throwable thrown = catchThrowable(() -> new TrainMatch(players, new SplittableRandom(1)));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("참가자가 최대 인원인 4명이면 경기를 만든다")
    void acceptsFourPlayers() {
        // given
        List<PlayerInfo> players = List.of(MOCHA, CLOUD, RIVER, PEACH);

        // when
        TrainMatch match = new TrainMatch(players, new SplittableRandom(1));

        // then
        assertThat(match.participants())
                .extracting(TrainMatch.Participant::playerId)
                .containsExactly(3, 8, 11, 12);
    }

    @Test
    @DisplayName("참가자가 5명이면 경기를 만들지 않는다")
    void rejectsFivePlayers() {
        // given
        List<PlayerInfo> players = List.of(
                new PlayerInfo(0, "a", 0, 0, 0, Direction.DOWN),
                new PlayerInfo(1, "b", 1, 0, 0, Direction.DOWN),
                new PlayerInfo(2, "c", 2, 0, 0, Direction.DOWN),
                new PlayerInfo(3, "d", 3, 0, 0, Direction.DOWN),
                new PlayerInfo(4, "e", 4, 0, 0, Direction.DOWN));

        // when
        Throwable thrown = catchThrowable(() -> new TrainMatch(players, new SplittableRandom(1)));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("같은 플레이어 ID가 두 번 있으면 경기를 만들지 않는다")
    void rejectsDuplicatePlayerId() {
        // given
        List<PlayerInfo> players = List.of(MOCHA, new PlayerInfo(3, "구름", 2, 956, 470, Direction.LEFT));

        // when
        Throwable thrown = catchThrowable(() -> new TrainMatch(players, new SplittableRandom(1)));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("생성 후 로비 목록이 바뀌어도 경기 명단은 유지된다")
    void snapshotsRoster() {
        // given
        List<PlayerInfo> players = new ArrayList<>(List.of(MOCHA, CLOUD));
        TrainMatch match = new TrainMatch(players, new SplittableRandom(1));

        // when
        players.clear();

        // then
        assertThat(match.participants())
                .extracting(TrainMatch.Participant::playerId)
                .containsExactly(3, 8);
    }

    @Test
    @DisplayName("승객 목록은 밖에서 바꿀 수 없다")
    void passengersAreUnmodifiable() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));

        // when
        Throwable thrown = catchThrowable(() -> match.passengersOf(3).clear());

        // then
        assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("참가자가 움직여도 승객 배치는 그대로다")
    void passengersStayWhileParticipantMoves() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));
        List<Passenger> passengersBefore = match.passengersOf(3);
        match.setPressedDirections(3, Set.of(Direction.RIGHT));

        // when
        match.updateGame(1_000);

        // then
        assertThat(match.passengersOf(3)).isEqualTo(passengersBefore);
    }

    @Test
    @DisplayName("음수 경과 시간은 거절한다")
    void rejectsNegativeElapsedTime() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));

        // when
        Throwable thrown = catchThrowable(() -> match.updateGame(-1));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("경기 중 퇴장한 참가자의 방향 입력은 다음 갱신에 남지 않는다")
    void stopsDepartedPlayer() {
        // given
        TrainMatch match = new TrainMatch(List.of(MOCHA, CLOUD), new SplittableRandom(1));
        List<GamePlayerState> before = match.playerMoveStates();
        match.setPressedDirections(MOCHA.id(), Set.of(Direction.RIGHT));

        // when
        match.participantLeftWhilePlaying(MOCHA.id());
        match.updateGame(500);

        // then
        assertThat(match.playerMoveStates()).isEqualTo(before);
    }
}
