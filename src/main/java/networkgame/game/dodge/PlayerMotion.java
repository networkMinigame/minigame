package networkgame.game.dodge;

import java.util.Set;
import networkgame.game.dodge.DodgeArena.Position;
import networkgame.protocol.Direction;

/** 한 tick 동안의 출발점과 초당 이동량. 벽에 닿은 축만 멈추고 다른 축은 계속 이동한다. */
record PlayerMotion(Position start, double vx, double vy) {
    private static final double MILLIS_PER_SECOND = 1_000.0;
    private static final double SPEED_CELLS_PER_SECOND = 2.0;
    private static final double MIN = DodgeArena.PLAYER_RADIUS;
    private static final double MAX = DodgeArena.GRID_SIZE - MIN;

    static PlayerMotion from(Position start, Set<Direction> pressed) {
        int dx = 0;
        int dy = 0;
        for (Direction direction : pressed) {
            dx += direction.dx();
            dy += direction.dy();
        }
        double length = Math.hypot(dx, dy);
        if (length == 0) return new PlayerMotion(start, 0, 0);
        return new PlayerMotion(start, dx / length * SPEED_CELLS_PER_SECOND, dy / length * SPEED_CELLS_PER_SECOND);
    }

    Position positionAfterMillis(double elapsedMillis) {
        double seconds = elapsedMillis / MILLIS_PER_SECOND;
        return new Position(
                Math.clamp(start.x() + vx * seconds, MIN, MAX), Math.clamp(start.y() + vy * seconds, MIN, MAX));
    }

    Direction facingDirection(Direction previous) {
        if (vx != 0) return vx < 0 ? Direction.LEFT : Direction.RIGHT;
        if (vy != 0) return vy < 0 ? Direction.UP : Direction.DOWN;
        return previous;
    }

    /** 무적 종료 후의 경로를 벽에 닿는 시각마다 나눠 각 직선 구간만 검사한다. */
    boolean collidesWith(DogWaves.Dog dog, long tickStartMillis, long tickEndMillis, long vulnerableFromMillis) {
        double segmentStartMillis = (double) Math.max(tickStartMillis, vulnerableFromMillis);
        if (segmentStartMillis > tickEndMillis) return false;

        for (double wallMillis : orderedWallContactTimesMillis(tickStartMillis)) {
            if (wallMillis <= segmentStartMillis) continue;
            if (wallMillis >= tickEndMillis) break;

            if (collidesInSegment(dog, tickStartMillis, segmentStartMillis, wallMillis)) return true;
            segmentStartMillis = wallMillis;
        }

        return collidesInSegment(dog, tickStartMillis, segmentStartMillis, (double) tickEndMillis);
    }

    private double[] orderedWallContactTimesMillis(long tickStartMillis) {
        double xWallMillis = wallContactTimeMillis(tickStartMillis, start.x(), vx);
        double yWallMillis = wallContactTimeMillis(tickStartMillis, start.y(), vy);
        return new double[] {Math.min(xWallMillis, yWallMillis), Math.max(xWallMillis, yWallMillis)};
    }

    private boolean collidesInSegment(DogWaves.Dog dog, long tickStartMillis, double fromMillis, double untilMillis) {
        Position startPosition = positionAfterMillis(fromMillis - tickStartMillis);
        Position endPosition = positionAfterMillis(untilMillis - tickStartMillis);
        PlayerStep step = new PlayerStep(startPosition, endPosition, fromMillis, untilMillis);
        return DogCollision.collidesWithPlayer(dog, step);
    }

    private static double wallContactTimeMillis(long tickStartMillis, double coordinate, double velocity) {
        if (velocity == 0) return Double.POSITIVE_INFINITY;
        double wallCoordinate = velocity > 0 ? MAX : MIN;
        double secondsToWall = (wallCoordinate - coordinate) / velocity;
        return tickStartMillis + secondsToWall * MILLIS_PER_SECOND;
    }
}
