package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SequencedMap;
import java.util.Set;
import java.util.random.RandomGenerator;
import networkgame.game.MiniGame;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.GameStanding;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.PlayerInfo;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 경기 상태는 DispatcherLoop 스레드에서만 변경한다. */
public final class DodgeMatch implements MiniGame {
    private static final Logger log = LoggerFactory.getLogger(DodgeMatch.class);

    public record Participant(
            int playerId,
            String name,
            int character,
            DodgeArena.Position position,
            Direction facingDirection,
            DodgeHealth dodgeHealth) {
        public Participant {
            java.util.Objects.requireNonNull(dodgeHealth);
        }

        Participant(int playerId, String name, int character, DodgeArena.Position position, Direction facingDirection) {
            this(playerId, name, character, position, facingDirection, DodgeHealth.initial());
        }
    }

    public enum FinishReason {
        LAST_SURVIVOR,
        ALL_DEPARTED,
        NO_SURVIVORS
    }

    public record Outcome(FinishReason finishReason, OptionalInt winnerId) {}

    private final DogWaves dogWaves;
    private final List<PlayerInfo> playersAtStart;
    private Outcome outcome;
    private List<Participant> participants;
    private final SequencedMap<Integer, Long> eliminationMillisByPlayerId = new LinkedHashMap<>();
    private final Map<Integer, Set<Direction>> pressedDirectionsByPlayerId = new HashMap<>();

    public DodgeMatch(List<PlayerInfo> lobbyPlayers) {
        this(lobbyPlayers, RandomGenerator.getDefault());
    }

    public DodgeMatch(List<PlayerInfo> lobbyPlayers, RandomGenerator random) {
        playersAtStart = List.copyOf(lobbyPlayers);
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
        if (outcome != null) return;
        if (!hasParticipant(playerId)) {
            log.debug("경기 이동 입력 무시 playerId={} reason=NOT_PARTICIPANT", playerId);
            return;
        }
        if (isEliminated(playerId)) {
            return;
        }
        pressedDirectionsByPlayerId.put(playerId, Set.copyOf(pressedDirections));
    }

    @Override
    public void updateGame(long elapsedMillis) {
        if (outcome != null) return;
        movePlayersAndApplyHits(elapsedMillis);
        dogWaves.advance(elapsedMillis);
    }

    @Override
    public Optional<ServerMsg.GameResult> resultIfReady() {
        finishIfReady();
        if (outcome == null) return Optional.empty();
        return Optional.of(new ServerMsg.GameResult(MiniGameType.DODGE, standings()));
    }

    private void finishIfReady() {
        if (outcome != null) return;

        List<Integer> survivors = participants.stream()
                .map(Participant::playerId)
                .filter(playerId -> !isEliminated(playerId))
                .toList();
        if (survivors.size() > 1) return;

        if (!survivors.isEmpty()) {
            outcome = new Outcome(FinishReason.LAST_SURVIVOR, OptionalInt.of(survivors.getFirst()));
        } else {
            FinishReason reason = participants.isEmpty() ? FinishReason.ALL_DEPARTED : FinishReason.NO_SURVIVORS;
            outcome = new Outcome(reason, OptionalInt.empty());
        }
        pressedDirectionsByPlayerId.clear();
        log.info("돌진 피하기 경기 종료 reason={}", outcome.finishReason());
    }

    /** 확정된 종료 사유와 1위 참가자를 반환한다. */
    public Optional<Outcome> outcome() {
        return Optional.ofNullable(outcome);
    }

    /** 퇴장자까지 포함한 시작 명단을 기준으로 확정된 경기의 순위를 반환한다. */
    public List<GameStanding> standings() {
        if (outcome == null) {
            throw new IllegalStateException("경기가 끝난 뒤 순위를 조회할 수 있습니다.");
        }
        return DodgeStandings.calculate(playersAtStart, eliminationMillisByPlayerId, outcome.winnerId());
    }

    @Override
    public List<ServerMsg> periodicMessages() {
        List<DogState> dogs = dogCharges().stream().map(DodgeMatch::dogStateOf).toList();
        log.trace("강아지 웨이브 상태 전송 dogCount={}", dogs.size());
        return List.of(new ServerMsg.DogWaveState(dogs));
    }

    private static DogState dogStateOf(DogCharge dog) {
        DogState.Phase phase = switch (dog.phase()) {
            case WARNING -> DogState.Phase.WARNING;
            case CHARGING -> DogState.Phase.CHARGING;
        };
        return new DogState(
                dog.id(),
                dog.direction(),
                dog.lane(),
                phase,
                dog.position().x(),
                dog.position().y());
    }

    @Override
    public void participantLeftWhileLoading(int playerId) {
        removeParticipant(playerId);
    }

    @Override
    public void participantLeftWhilePlaying(int playerId) {
        eliminateDepartingParticipant(playerId);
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
        long tickEndMillis = dogWaves.gameMillis() + elapsedMillis;
        List<Participant> moved = new ArrayList<>(participants.size());
        for (Participant participant : participants) {
            int id = participant.playerId();
            if (isEliminated(id)) {
                moved.add(participant);
                continue;
            }
            PlayerMotion motion =
                    PlayerMotion.from(participant.position(), pressedDirectionsByPlayerId.getOrDefault(id, Set.of()));
            Participant updated = updateParticipant(participant, motion, elapsedMillis);
            if (updated.dodgeHealth().lives() == 0) {
                recordElimination(id, tickEndMillis);
                pressedDirectionsByPlayerId.remove(id);
            }
            moved.add(updated);
        }
        participants = List.copyOf(moved);
    }

    /** 한 tick에 여러 강아지가 닿아도 목숨은 한 번만 차감한다. */
    private DodgeHealth healthAfterMovement(DodgeHealth health, PlayerMotion motion, long elapsedMillis) {
        long tickStart = dogWaves.gameMillis();
        long tickEnd = tickStart + elapsedMillis;
        if (!health.canBeHitAt(tickEnd)) return health;

        long vulnerableFrom = Math.max(tickStart, health.invulnerableUntilMillis());
        List<PlayerStep> vulnerableSteps = motion.stepsBetween(tickStart, vulnerableFrom, tickEnd);
        return dogWaves.collidesWith(vulnerableSteps) ? health.afterHit(tickEnd) : health;
    }

    /** 경기 중 퇴장을 탈락으로 기록하고 해당 참가자를 전송 목록에서 제거한다. */
    public void eliminateDepartingParticipant(int playerId) {
        if (outcome == null && hasParticipant(playerId)) {
            recordElimination(playerId, dogWaves.gameMillis());
            removeParticipant(playerId);
        }
    }

    /** 먼저 목숨을 잃은 참가자가 나중에 퇴장해도 최초 탈락 시각을 보존한다. */
    private void recordElimination(int playerId, long elapsedMillis) {
        eliminationMillisByPlayerId.putIfAbsent(playerId, elapsedMillis);
    }

    /** 최초 탈락 시각을 기록 순서대로 반환한다. 공동 순위는 기록 순서와 무관하게 시각으로 판정한다. */
    public SequencedMap<Integer, Long> eliminationTimes() {
        return Collections.unmodifiableSequencedMap(new LinkedHashMap<>(eliminationMillisByPlayerId));
    }

    /** 참가자를 경기 명단에서 제거하고 입력을 정리한다. */
    public void removeParticipant(int playerId) {
        if (outcome != null) return;
        participants = participants.stream()
                .filter(participant -> participant.playerId() != playerId)
                .toList();
        pressedDirectionsByPlayerId.remove(playerId);
    }

    private boolean isEliminated(int playerId) {
        return eliminationMillisByPlayerId.containsKey(playerId);
    }

    private boolean hasParticipant(int playerId) {
        return participants.stream().anyMatch(participant -> participant.playerId() == playerId);
    }

    /** 정지 중에도 피격될 수 있으므로 위치와 피격 상태를 함께 갱신한다. */
    private Participant updateParticipant(Participant participant, PlayerMotion motion, long elapsedMillis) {
        DodgeHealth health = healthAfterMovement(participant.dodgeHealth(), motion, elapsedMillis);
        DodgeArena.Position previous = participant.position();
        DodgeArena.Position next = motion.positionAfterMillis((double) elapsedMillis);
        Direction facingDirection = motion.facingDirection(participant.facingDirection());
        if (isPositionAndDirectionUnchanged(participant, next, facingDirection)
                && health.equals(participant.dodgeHealth())) {
            return participant;
        }
        log.trace(
                "경기 상태 변경 playerId={} from={} to={} direction={}",
                participant.playerId(),
                previous,
                next,
                facingDirection);
        return new Participant(
                participant.playerId(), participant.name(), participant.character(), next, facingDirection, health);
    }

    private boolean isPositionAndDirectionUnchanged(
            Participant participant, DodgeArena.Position nextPosition, Direction nextDirection) {
        return nextPosition.equals(participant.position()) && nextDirection == participant.facingDirection();
    }

    @Override
    public List<GamePlayerState> playerMoveStates() {
        return participants.stream().map(this::toGamePlayerState).toList();
    }

    /** 위치와 목숨, 무적 여부를 같은 경기 시각의 상태로 묶는다. */
    private GamePlayerState toGamePlayerState(Participant participant) {
        DodgeHealth health = participant.dodgeHealth();
        return new GamePlayerState(
                participant.playerId(),
                participant.position().x(),
                participant.position().y(),
                participant.facingDirection(),
                health.lives(),
                health.isInvulnerableAt(dogWaves.gameMillis()));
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
