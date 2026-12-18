package networkgame.game.train;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import networkgame.game.MiniGame;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.PlayerInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 경기 상태는 DispatcherLoop 스레드에서만 변경한다. */
public final class TrainMatch implements MiniGame {
    private static final Logger log = LoggerFactory.getLogger(TrainMatch.class);

    public record Participant(
            int playerId, String name, int character, TrainCarriage.FootPosition foot, Direction facingDirection) {}

    private final List<Participant> participants;
    private final int passengerCount;
    private final Map<Integer, List<Passenger>> passengersByPlayerId;

    public TrainMatch(List<PlayerInfo> lobbyPlayers, RandomGenerator randomGenerator) {
        List<PlayerInfo> playersAtStart = List.copyOf(lobbyPlayers);
        requireStartablePlayerCount(playersAtStart);
        requireUniquePlayerIds(playersAtStart);
        participants = placeAtEntry(playersAtStart);
        passengerCount = PassengerGenerator.randomCount(randomGenerator);
        passengersByPlayerId = generatePassengersForEach(participants, randomGenerator, passengerCount);
        log.info("열차 경기 배치 participants={} passengerCount={}", participants.size(), passengerCount);
    }

    private static void requireStartablePlayerCount(List<PlayerInfo> players) {
        if (!TrainCarriage.canStartWith(players.size())) {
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

    private static List<Participant> placeAtEntry(List<PlayerInfo> players) {
        List<Participant> placed = new ArrayList<>();
        for (PlayerInfo player : players) {
            placed.add(new Participant(
                    player.id(), player.name(), player.character(), TrainCarriage.ENTRY, Direction.RIGHT));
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

    // 이동은 후속 이슈에서 구현한다.
    @Override
    public void setPressedDirections(int playerId, Set<Direction> pressedDirections) {
        log.trace("열차 경기 이동 입력 무시 playerId={} reason=MOVEMENT_NOT_IMPLEMENTED", playerId);
    }

    @Override
    public void updateGame(long elapsedMillis) {
        if (elapsedMillis < 0) {
            throw new IllegalArgumentException("경과 시간은 음수일 수 없습니다.");
        }
    }

    @Override
    public List<GamePlayerState> playerMoveStates() {
        return participants.stream()
                .map(participant -> new GamePlayerState(
                        participant.playerId(),
                        participant.foot().x(),
                        participant.foot().y(),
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
                        participant.foot().x(),
                        participant.foot().y()))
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
}
