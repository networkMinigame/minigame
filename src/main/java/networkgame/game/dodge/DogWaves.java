package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import networkgame.protocol.Direction;

/** 경기마다 새로 생성하며 시간은 DispatcherLoop가 전달한 경과 시간만 사용한다. */
final class DogWaves {
    private static final List<Direction> DIRECTIONS = List.of(Direction.RIGHT, Direction.LEFT, Direction.DOWN);
    private static final long WARNING_MILLIS = 1_000;
    private static final int DOGS_PER_WAVE = 3;
    private static final List<Double> SPEEDS_CELLS_PER_SECOND = List.of(3.0, 3.5, 4.0, 4.5, 5.0);
    private static final long INITIAL_INTERVAL_MILLIS = 3_000;
    private static final long MIN_INTERVAL_MILLIS = 1_000;
    private static final long DIFFICULTY_STEP_MILLIS = 10_000;
    private static final long INTERVAL_REDUCTION_MILLIS = 500;

    private final RandomGenerator randomGenerator;
    private final List<Dog> dogs = new ArrayList<>();
    private long gameMillis;
    private long lastWaveMillis;
    private long nextId;

    DogWaves(RandomGenerator randomGenerator) {
        this.randomGenerator = randomGenerator;
        startWave();
    }

    /** 기존 강아지는 지연된 시간까지 이동시키되, 밀린 웨이브는 지금부터 한 번만 예고한다. */
    void advance(long elapsedMillis) {
        gameMillis += elapsedMillis;
        dogs.removeIf(dog -> gameMillis > dog.chargeEndMillis());
        if (gameMillis - lastWaveMillis >= intervalMillis(lastWaveMillis)) {
            startWave();
        }
    }

    private static long intervalMillis(long waveStartMillis) {
        long steps = waveStartMillis / DIFFICULTY_STEP_MILLIS;
        return Math.max(MIN_INTERVAL_MILLIS, INITIAL_INTERVAL_MILLIS - steps * INTERVAL_REDUCTION_MILLIS);
    }

    /** 뽑은 줄과 속도를 후보에서 제거해 같은 웨이브 안에서는 겹치지 않게 한다. */
    private void startWave() {
        Direction direction = DIRECTIONS.get(randomGenerator.nextInt(DIRECTIONS.size()));
        List<Integer> lanes = createAvailableLanes();
        List<Double> speeds = new ArrayList<>(SPEEDS_CELLS_PER_SECOND);
        for (int i = 0; i < DOGS_PER_WAVE; i++) {
            int lane = removeRandom(lanes);
            double speed = removeRandom(speeds);
            dogs.add(new Dog(nextId++, direction, lane, gameMillis, speed));
        }
        lastWaveMillis = gameMillis;
    }

    private static List<Integer> createAvailableLanes() {
        List<Integer> lanes = new ArrayList<>(DodgeArena.GRID_SIZE);
        for (int lane = 0; lane < DodgeArena.GRID_SIZE; lane++) {
            lanes.add(lane);
        }
        return lanes;
    }

    private <T> T removeRandom(List<T> candidates) {
        return candidates.remove(randomGenerator.nextInt(candidates.size()));
    }

    long gameMillis() {
        return gameMillis;
    }

    /** advance에서 퇴장한 강아지를 제거하기 전에 현재 tick의 접촉을 확인한다. */
    boolean collidesWith(List<PlayerStep> steps) {
        for (PlayerStep step : steps) {
            for (Dog dog : dogs) {
                if (DogCollision.collidesWithPlayer(dog, step)) return true;
            }
        }
        return false;
    }

    List<DogCharge> snapshot() {
        return dogs.stream().map(dog -> dog.stateAt(gameMillis)).toList();
    }

    record Dog(long id, Direction direction, int lane, long warningStartMillis, double cellsPerSecond) {
        private static final double MILLIS_PER_SECOND = 1_000.0;

        double chargeEndMillis() {
            return chargeStartMillis() + DodgeArena.GRID_SIZE * MILLIS_PER_SECOND / cellsPerSecond;
        }

        double chargeStartMillis() {
            return (double) (warningStartMillis + WARNING_MILLIS);
        }

        /** 예고 중에는 출발선에 머물고 이후에는 돌진에 사용한 시간만 거리로 바꾼다. */
        private double distanceAt(double nowMillis) {
            double runningMillis = Math.max(0, nowMillis - chargeStartMillis());
            return runningMillis * cellsPerSecond / MILLIS_PER_SECOND;
        }

        DogCharge stateAt(long nowMillis) {
            DogCharge.Phase phase =
                    nowMillis < chargeStartMillis() ? DogCharge.Phase.WARNING : DogCharge.Phase.CHARGING;
            return new DogCharge(id, direction, lane, phase, centerAt((double) nowMillis));
        }

        DodgeArena.Position centerAt(double nowMillis) {
            double distance = distanceAt(nowMillis);
            double center = lane + 0.5;
            return switch (direction) {
                case RIGHT -> new DodgeArena.Position(distance, center);
                case LEFT -> new DodgeArena.Position(DodgeArena.GRID_SIZE - distance, center);
                case DOWN -> new DodgeArena.Position(center, distance);
                case UP -> throw new IllegalStateException("지원하지 않는 돌진 방향: " + direction);
            };
        }
    }
}
