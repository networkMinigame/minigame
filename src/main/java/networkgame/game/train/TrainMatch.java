package networkgame.game.train;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import networkgame.game.MiniGame;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.passenger.Passenger;
import networkgame.game.train.passenger.PassengerGenerator;
import networkgame.game.train.rules.TrainRules;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PassengerState;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.PlayerPassengers;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 경기 상태는 DispatcherLoop 스레드에서만 변경한다. */
public final class TrainMatch implements MiniGame {
    private static final Logger log = LoggerFactory.getLogger(TrainMatch.class);

    public record Participant(
            int playerId,
            String name,
            int character,
            TrainCarriage.FootPosition footPosition,
            Direction facingDirection) {}

    private List<Participant> participants;
    private final Map<Integer, Set<Direction>> pressedDirectionsByPlayerId = new HashMap<>();
    private final Map<Integer, Integer> countsByPlayerId = new HashMap<>();
    private final int passengerCount;
    private final Map<Integer, List<Passenger>> passengersByPlayerId;
    private long playedMillis;

    public TrainMatch(List<PlayerInfo> lobbyPlayers, RandomGenerator randomGenerator) {
        List<PlayerInfo> playersAtStart = List.copyOf(lobbyPlayers);
        requireStartablePlayerCount(playersAtStart);
        requireUniquePlayerIds(playersAtStart);
        participants = placeAtStart(playersAtStart);
        passengerCount = PassengerGenerator.randomCount(randomGenerator);
        passengersByPlayerId = generatePassengersForEach(participants, randomGenerator, passengerCount);
        log.info("열차 경기 배치 participants={} passengerCount={}", participants.size(), passengerCount);
    }

    private static void requireStartablePlayerCount(List<PlayerInfo> players) {
        if (!TrainRules.canStartWith(players.size())) {
            throw new IllegalArgumentException("경기 참가자는 2~4명이어야 합니다.");
        }
    }

    private static void requireUniquePlayerIds(List<PlayerInfo> players) {
        long distinctPlayerIdCount =
                players.stream().map(PlayerInfo::id).distinct().count();
        if (distinctPlayerIdCount != players.size()) {
            throw new IllegalArgumentException("경기 참가자의 플레이어 ID가 중복됩니다.");
        }
    }

    private static List<Participant> placeAtStart(List<PlayerInfo> players) {
        List<Participant> placed = new ArrayList<>();
        for (PlayerInfo player : players) {
            placed.add(new Participant(
                    player.id(), player.name(), player.character(), TrainCarriage.START, TrainCarriage.START_FACING));
        }
        return List.copyOf(placed);
    }

    private static Map<Integer, List<Passenger>> generatePassengersForEach(
            List<Participant> participants, RandomGenerator randomGenerator, int passengerCount) {
        Map<Integer, List<Passenger>> generatedPassengers = new HashMap<>();
        for (Participant participant : participants) {
            generatedPassengers.put(
                    participant.playerId(), PassengerGenerator.generate(randomGenerator, passengerCount));
        }
        return Map.copyOf(generatedPassengers);
    }

    @Override
    public List<ServerMsg> messagesAfterStart() {
        ServerMsg.TrainPassengers passengers = new ServerMsg.TrainPassengers(playerPassengers());
        log.info(
                "열차 승객 배치 전송 participants={} passengerCount={}",
                passengers.players().size(),
                passengerCount);
        return List.of(passengers);
    }

    @Override
    public void participantLeftWhileLoading(int playerId) {
        pressedDirectionsByPlayerId.remove(playerId);
    }

    @Override
    public void participantLeftWhilePlaying(int playerId) {
        pressedDirectionsByPlayerId.remove(playerId);
    }

    @Override
    public void setPressedDirections(int playerId, Set<Direction> pressedDirections) {
        if (!hasParticipant(playerId)) {
            log.debug("열차 경기 이동 입력 무시 playerId={} reason=NOT_PARTICIPANT", playerId);
            return;
        }
        pressedDirectionsByPlayerId.put(playerId, Set.copyOf(pressedDirections));
    }

    private boolean hasParticipant(int playerId) {
        return participants.stream().anyMatch(participant -> participant.playerId() == playerId);
    }

    @Override
    public boolean handleGameSpecificInput(int playerId, ClientMsg message) {
        if (!(message instanceof ClientMsg.TrainCount(int count))) return false;
        submitCount(playerId, count);
        return true;
    }

    public void submitCount(int playerId, int count) {
        if (isTimeUp()) {
            log.debug("열차 답안 무시 playerId={} reason=TIME_UP", playerId);
        } else if (count < 0) {
            log.debug("열차 답안 무시 playerId={} reason=NEGATIVE_COUNT", playerId);
        } else if (!hasParticipant(playerId)) {
            log.debug("열차 답안 무시 playerId={} reason=NOT_PARTICIPANT", playerId);
        } else {
            countsByPlayerId.put(playerId, count);
        }
    }

    @Override
    public Optional<ServerMsg.GameResult> resultIfReady() {
        if (!isTimeUp()) return Optional.empty();
        return Optional.of(new ServerMsg.GameResult(MiniGameType.TRAIN, standings()));
    }

    public List<GameStanding> standings() {
        if (!isTimeUp()) {
            throw new IllegalStateException("경기가 끝난 뒤 순위를 조회할 수 있습니다.");
        }
        return TrainStandings.calculate(participants, passengerCount, countsByPlayerId);
    }

    @Override
    public void updateGame(long elapsedMillis) {
        if (elapsedMillis < 0) {
            throw new IllegalArgumentException("경과 시간은 음수일 수 없습니다.");
        }
        long playableMillis = Math.min(elapsedMillis, remainingMillis());
        if (playableMillis == 0) {
            return;
        }
        playedMillis += playableMillis;
        moveAllFor(playableMillis);
        logIfTimeUp();
    }

    private void moveAllFor(long elapsedMillis) {
        participants = participants.stream()
                .map(participant -> moveHorizontally(participant, elapsedMillis))
                .toList();
    }

    private long remainingMillis() {
        return TrainRules.TIME_LIMIT_MILLIS - playedMillis;
    }

    private void logIfTimeUp() {
        if (isTimeUp()) {
            log.info("열차 경기 마감 playedMillis={}", playedMillis);
        }
    }

    /** 제한 시간이 지나면 더는 움직이지 않는다. */
    public boolean isTimeUp() {
        return remainingMillis() == 0;
    }

    private Participant moveHorizontally(Participant participant, long elapsedMillis) {
        int horizontal = horizontalInput(participant.playerId());
        if (horizontal == 0) {
            return participant;
        }
        double nextX = limitToWalkableRange(participant.footPosition().x() + horizontal * walkDistance(elapsedMillis));
        return movedTo(participant, nextX, facingOf(horizontal));
    }

    private static double walkDistance(long elapsedMillis) {
        return TrainRules.PLAYER_PIXELS_PER_SECOND * elapsedMillis / 1000.0;
    }

    private static Direction facingOf(int horizontal) {
        return horizontal < 0 ? Direction.LEFT : Direction.RIGHT;
    }

    private static Participant movedTo(Participant participant, double nextX, Direction facingDirection) {
        TrainCarriage.FootPosition nextFoot =
                new TrainCarriage.FootPosition(nextX, participant.footPosition().y());
        return new Participant(
                participant.playerId(), participant.name(), participant.character(), nextFoot, facingDirection);
    }

    private int horizontalInput(int playerId) {
        Set<Direction> pressedDirections = pressedDirectionsByPlayerId.getOrDefault(playerId, Set.of());
        int horizontal = 0;
        for (Direction pressedDirection : pressedDirections) {
            horizontal += pressedDirection.dx();
        }
        return horizontal;
    }

    private static double limitToWalkableRange(double x) {
        return Math.clamp(x, TrainCarriage.PLAYER_MIN_X, TrainCarriage.PLAYER_MAX_X);
    }

    @Override
    public List<GamePlayerState> playerMoveStates() {
        return participants.stream()
                .map(participant -> new GamePlayerState(
                        participant.playerId(),
                        participant.footPosition().x(),
                        participant.footPosition().y(),
                        participant.facingDirection()))
                .toList();
    }

    @Override
    public List<GamePlayerInfo> startingPlayers() {
        return participants.stream()
                .map(participant -> new GamePlayerInfo(
                        participant.playerId(),
                        participant.name(),
                        participant.character(),
                        participant.footPosition().x(),
                        participant.footPosition().y()))
                .toList();
    }

    public List<Participant> participants() {
        return participants;
    }

    public int passengerCount() {
        return passengerCount;
    }

    public List<Passenger> passengersOf(int playerId) {
        List<Passenger> passengers = passengersByPlayerId.get(playerId);
        if (passengers == null) {
            throw new IllegalArgumentException("경기 참가자가 아닌 플레이어입니다. playerId=" + playerId);
        }
        return passengers;
    }

    /** 참가자 순서대로 각자의 승객을 메시지에 실을 값으로 돌려준다. */
    public List<PlayerPassengers> playerPassengers() {
        return participants.stream().map(this::playerPassengersOf).toList();
    }

    private PlayerPassengers playerPassengersOf(Participant participant) {
        int playerId = participant.playerId();
        return new PlayerPassengers(playerId, passengerStatesOf(playerId));
    }

    public List<PassengerState> passengerStatesOf(int playerId) {
        return passengersOf(playerId).stream().map(TrainMatch::passengerStateOf).toList();
    }

    private static PassengerState passengerStateOf(Passenger passenger) {
        return new PassengerState(
                passenger.id(),
                passenger.appearance(),
                passenger.footPosition().x(),
                passenger.footPosition().y(),
                passenger.depthY(),
                passenger.facingDirection());
    }
}
