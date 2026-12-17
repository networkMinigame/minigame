package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.protocol.Direction;

/** 경기마다 새로 생성하며 시간은 DispatcherLoop가 전달한 경과 시간만 사용한다. */
final class DogWaves {
    private static final List<Direction> DIRECTIONS = List.of(Direction.RIGHT, Direction.LEFT, Direction.DOWN);
    private static final long WARNING_MILLIS = 1_000;
    private static final double CELLS_PER_SECOND = 4.0;
    private static final long INITIAL_INTERVAL_MILLIS = 3_000;
    private static final long MIN_INTERVAL_MILLIS = 1_000;
    private static final long DIFFICULTY_STEP_MILLIS = 10_000;
    private static final long INTERVAL_REDUCTION_MILLIS = 500;

    private final RandomGenerator random;
    private final List<Dog> dogs = new ArrayList<>();
    private long gameMillis;
    private long lastWaveMillis;
    private long nextId;

    DogWaves(RandomGenerator random) {
        this.random = random;
        startWave();
    }

    /** 기존 강아지는 지연된 시간까지 이동시키되, 밀린 웨이브는 지금부터 한 번만 예고한다. */
    void advance(long elapsedMillis) {
        gameMillis += elapsedMillis;
        dogs.removeIf(dog -> dog.distanceAt(gameMillis) > DodgeArena.GRID_SIZE);
        if (gameMillis - lastWaveMillis >= intervalMillis(lastWaveMillis)) {
            startWave();
        }
    }

    private static long intervalMillis(long waveStartMillis) {
        long steps = waveStartMillis / DIFFICULTY_STEP_MILLIS;
        return Math.max(MIN_INTERVAL_MILLIS, INITIAL_INTERVAL_MILLIS - steps * INTERVAL_REDUCTION_MILLIS);
    }

    /** 두 번째 줄은 첫 줄을 제외한 나머지 중에서 재추첨 없이 고른다. */
    private void startWave() {
        Direction direction = DIRECTIONS.get(random.nextInt(DIRECTIONS.size()));
        int first = random.nextInt(DodgeArena.GRID_SIZE);
        int second = random.nextInt(DodgeArena.GRID_SIZE - 1);
        if (second >= first) second++;
        dogs.add(new Dog(nextId++, direction, first, gameMillis));
        dogs.add(new Dog(nextId++, direction, second, gameMillis));
        lastWaveMillis = gameMillis;
    }

    List<DogCharge> snapshot() {
        return dogs.stream().map(dog -> dog.stateAt(gameMillis)).toList();
    }

    private record Dog(long id, Direction direction, int lane, long warningStartMillis) {
        /** 예고 중에는 출발선에 머물고 이후에는 돌진에 사용한 시간만 거리로 바꾼다. */
        double distanceAt(long nowMillis) {
            long runningMillis = Math.max(0, nowMillis - warningStartMillis - WARNING_MILLIS);
            return runningMillis * CELLS_PER_SECOND / 1_000;
        }

        DogCharge stateAt(long nowMillis) {
            DogCharge.Phase phase = nowMillis - warningStartMillis < WARNING_MILLIS
                    ? DogCharge.Phase.WARNING
                    : DogCharge.Phase.CHARGING;
            double distance = distanceAt(nowMillis);
            double center = lane + 0.5;
            DodgeArena.Position position = switch (direction) {
                case RIGHT -> new DodgeArena.Position(distance, center);
                case LEFT -> new DodgeArena.Position(DodgeArena.GRID_SIZE - distance, center);
                case DOWN -> new DodgeArena.Position(center, distance);
                case UP -> throw new IllegalStateException("지원하지 않는 돌진 방향: " + direction);
            };
            return new DogCharge(id, direction, lane, phase, position);
        }
    }
}
