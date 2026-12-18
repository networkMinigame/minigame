package networkgame.game.dodge;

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
public final class DodgeMatch implements MiniGame {
    private static final Logger log = LoggerFactory.getLogger(DodgeMatch.class);
    private static final double MOVE_CELLS_PER_SECOND = 2.0;

    public record Participant(
            int playerId, String name, int character, DodgeArena.Position position, Direction facingDirection) {}

    private final DogWaves dogWaves;
    private List<Participant> participants;
    private final Map<Integer, Set<Direction>> pressedDirectionsByPlayerId = new HashMap<>();

    public DodgeMatch(List<PlayerInfo> lobbyPlayers) {
        this(lobbyPlayers, RandomGenerator.getDefault());
    }

    public DodgeMatch(List<PlayerInfo> lobbyPlayers, RandomGenerator random) {
        List<PlayerInfo> playersAtStart = List.copyOf(lobbyPlayers);
        List<DodgeArena.Position> startingPositions = DodgeArena.startingPositionsFor(playersAtStart.size());
        requireUniquePlayerIds(playersAtStart);
        List<Participant> participantsWithStartingPositions = new ArrayList<>();

        for (int index = 0; index < playersAtStart.size(); index++) {
            PlayerInfo player = playersAtStart.get(index);
            participantsWithStartingPositions.add(new Participant(
                    player.id(), player.name(), player.character(), startingPositions.get(index), Direction.DOWN));
        }

        participants = List.copyOf(participantsWithStartingPositions);
        dogWaves = new DogWaves(random);
    }

    private static void requireUniquePlayerIds(List<PlayerInfo> players) {
        if (hasDuplicatePlayerId(players)) {
            throw new IllegalArgumentException("경기 참가자의 플레이어 ID가 중복됩니다.");
        }
    }

    private static boolean hasDuplicatePlayerId(List<PlayerInfo> players) {
        return players.stream().map(PlayerInfo::id).distinct().count() != players.size();
    }

    @Override
    public void setPressedDirections(int playerId, Set<Direction> pressedDirections) {
        if (!hasParticipant(playerId)) {
            log.debug("경기 이동 입력 무시 playerId={} reason=NOT_PARTICIPANT", playerId);
            return;
        }
        pressedDirectionsByPlayerId.put(playerId, Set.copyOf(pressedDirections));
    }

    @Override
    public void updateGame(long elapsedMillis) {
        movePlayers(elapsedMillis);
        dogWaves.advance(elapsedMillis);
    }

    /** 예고 중이거나 돌진 중인 강아지들의 현재 상태를 변경 불가능한 목록으로 반환한다. */
    public List<DogCharge> dogCharges() {
        return dogWaves.snapshot();
    }

    /** 지난 갱신 이후 경과 시간(밀리초)만큼 이동한다. 시계 조회와 대기는 호출자가 담당한다. */
    public void movePlayers(long elapsedMillis) {
        if (elapsedMillis < 0) {
            throw new IllegalArgumentException("이동 경과 시간은 음수일 수 없습니다.");
        }
        if (elapsedMillis == 0) {
            return;
        }
        participants = participants.stream()
                .map(participant -> moveParticipant(participant, elapsedMillis))
                .toList();
    }

    private boolean hasParticipant(int playerId) {
        return participants.stream().anyMatch(participant -> participant.playerId() == playerId);
    }

    private Participant moveParticipant(Participant participant, long elapsedMillis) {
        Set<Direction> pressedDirections = pressedDirectionsByPlayerId.getOrDefault(participant.playerId(), Set.of());
        int horizontal = 0;
        int vertical = 0;
        for (Direction direction : pressedDirections) {
            horizontal += direction.dx();
            vertical += direction.dy();
        }
        double inputLength = Math.hypot(horizontal, vertical);
        if (inputLength == 0) {
            return participant;
        }
        double distance = MOVE_CELLS_PER_SECOND * elapsedMillis / 1000.0;
        DodgeArena.Position previous = participant.position();
        DodgeArena.Position next = new DodgeArena.Position(
                limitToArenaBounds(previous.x() + horizontal / inputLength * distance),
                limitToArenaBounds(previous.y() + vertical / inputLength * distance));
        Direction facingDirection = facingDirectionFromInput(horizontal, vertical);
        if (isPositionAndDirectionUnchanged(participant, next, facingDirection)) {
            return participant;
        }
        log.trace(
                "경기 위치·방향 변경 playerId={} from={} to={} direction={}",
                participant.playerId(),
                previous,
                next,
                facingDirection);
        return new Participant(
                participant.playerId(), participant.name(), participant.character(), next, facingDirection);
    }

    private boolean isPositionAndDirectionUnchanged(
            Participant participant, DodgeArena.Position nextPosition, Direction nextDirection) {
        return nextPosition.equals(participant.position()) && nextDirection == participant.facingDirection();
    }

    private Direction facingDirectionFromInput(int horizontal, int vertical) {
        if (horizontal != 0) {
            return horizontal < 0 ? Direction.LEFT : Direction.RIGHT;
        }
        return vertical < 0 ? Direction.UP : Direction.DOWN;
    }

    private double limitToArenaBounds(double coordinate) {
        return Math.clamp(coordinate, DodgeArena.PLAYER_RADIUS, DodgeArena.GRID_SIZE - DodgeArena.PLAYER_RADIUS);
    }

    @Override
    public List<GamePlayerState> playerMoveStates() {
        return participants.stream()
                .map(participant -> new GamePlayerState(
                        participant.playerId(),
                        participant.position().x(),
                        participant.position().y(),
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
                        participant.position().x(),
                        participant.position().y()))
                .toList();
    }

    public List<Participant> participants() {
        return participants;
    }
}
