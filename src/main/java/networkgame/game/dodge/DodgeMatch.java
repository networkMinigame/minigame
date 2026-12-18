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

    public record Participant(
            int playerId, String name, int character, DodgeArena.Position position, Direction facingDirection) {}

    private final DogWaves dogWaves;
    private final Map<Integer, DodgeHealth> healthByPlayerId = new HashMap<>();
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
            healthByPlayerId.put(player.id(), DodgeHealth.initial());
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
        movePlayersAndApplyHits(elapsedMillis);
        dogWaves.advance(elapsedMillis);
    }

    /** 예고 중이거나 돌진 중인 강아지들의 현재 상태를 변경 불가능한 목록으로 반환한다. */
    public List<DogCharge> dogCharges() {
        return dogWaves.snapshot();
    }

    private void movePlayersAndApplyHits(long elapsedMillis) {
        if (elapsedMillis < 0) {
            throw new IllegalArgumentException("이동 경과 시간은 음수일 수 없습니다.");
        }
        if (elapsedMillis == 0) {
            return;
        }
        List<Participant> moved = new ArrayList<>(participants.size());
        for (Participant participant : participants) {
            int id = participant.playerId();
            PlayerMotion motion =
                    PlayerMotion.from(participant.position(), pressedDirectionsByPlayerId.getOrDefault(id, Set.of()));
            applyHitIfNeeded(id, motion, elapsedMillis);
            moved.add(moveParticipant(participant, motion, elapsedMillis));
        }
        participants = List.copyOf(moved);
    }

    /** 한 tick에 여러 강아지가 닿아도 목숨은 한 번만 차감한다. */
    private void applyHitIfNeeded(int id, PlayerMotion motion, long elapsedMillis) {
        DodgeHealth health = healthByPlayerId.get(id);
        long tickStart = dogWaves.gameMillis();
        long tickEnd = tickStart + elapsedMillis;
        if (!canBeHit(health, tickEnd)) return;

        long vulnerableFrom = Math.max(tickStart, health.invulnerableUntilMillis());
        List<PlayerStep> vulnerableSteps = motion.stepsBetween(tickStart, vulnerableFrom, tickEnd);
        if (dogWaves.collidesWith(vulnerableSteps)) {
            healthByPlayerId.put(id, health.afterHit(tickEnd));
        }
    }

    private static boolean canBeHit(DodgeHealth health, long tickEnd) {
        return health != null && health.canBeHitAt(tickEnd);
    }

    /** 퇴장한 참가자의 입력과 피격 상태를 정리한다. */
    public void playerLeft(int playerId) {
        pressedDirectionsByPlayerId.remove(playerId);
        healthByPlayerId.remove(playerId);
    }

    private boolean isInvulnerable(int playerId) {
        DodgeHealth health = healthOf(playerId);
        return health != null && health.isInvulnerableAt(dogWaves.gameMillis());
    }

    DodgeHealth healthOf(int playerId) {
        return healthByPlayerId.get(playerId);
    }

    private boolean hasParticipant(int playerId) {
        return healthByPlayerId.containsKey(playerId);
    }

    private Participant moveParticipant(Participant participant, PlayerMotion motion, long elapsedMillis) {
        if (motion.vx() == 0 && motion.vy() == 0) return participant;
        DodgeArena.Position previous = participant.position();
        DodgeArena.Position next = motion.positionAfterMillis((double) elapsedMillis);
        Direction facingDirection = motion.facingDirection(participant.facingDirection());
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

    @Override
    public List<GamePlayerState> playerMoveStates() {
        return participants.stream()
                .map(participant -> new GamePlayerState(
                        participant.playerId(),
                        participant.position().x(),
                        participant.position().y(),
                        participant.facingDirection(),
                        isInvulnerable(participant.playerId())))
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
