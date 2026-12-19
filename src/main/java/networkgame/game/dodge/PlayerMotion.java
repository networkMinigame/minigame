package networkgame.game.dodge;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import networkgame.game.dodge.DodgeArena.Position;
import networkgame.protocol.Direction;

/** 한 tick 동안의 출발점과 초당 이동량. 벽에 닿은 축만 멈추고 다른 축은 계속 이동한다. */
record PlayerMotion(Position startPosition, double vx, double vy) {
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
        double x = Math.clamp(startPosition.x() + vx * seconds, MIN, MAX);
        double y = Math.clamp(startPosition.y() + vy * seconds, MIN, MAX);
        return new Position(x, y);
    }

    Direction facingDirection(Direction previous) {
        if (vx != 0) return vx < 0 ? Direction.LEFT : Direction.RIGHT;
        if (vy != 0) return vy < 0 ? Direction.UP : Direction.DOWN;
        return previous;
    }

    /** 요청한 시간 범위에서 벽에 닿을 때마다 경로를 나눈다. 두 시각이 같으면 해당 순간도 포함한다. */
    List<PlayerStep> stepsBetween(long tickStartMillis, long fromMillis, long untilMillis) {
        if (fromMillis > untilMillis) return List.of();

        List<PlayerStep> steps = new ArrayList<>(3);
        double stepStartMillis = (double) fromMillis;
        for (double wallMillis : orderedWallContactTimesMillis(tickStartMillis)) {
            if (isStrictlyBetween(wallMillis, stepStartMillis, (double) untilMillis)) {
                steps.add(stepBetween(tickStartMillis, stepStartMillis, wallMillis));
                stepStartMillis = wallMillis;
            }
        }
        steps.add(stepBetween(tickStartMillis, stepStartMillis, (double) untilMillis));
        return steps;
    }

    private static boolean isStrictlyBetween(double millis, double fromMillis, double untilMillis) {
        return fromMillis < millis && millis < untilMillis;
    }

    private double[] orderedWallContactTimesMillis(long tickStartMillis) {
        double xWallMillis = wallContactTimeMillis(tickStartMillis, startPosition.x(), vx);
        double yWallMillis = wallContactTimeMillis(tickStartMillis, startPosition.y(), vy);
        double firstWallMillis = Math.min(xWallMillis, yWallMillis);
        double secondWallMillis = Math.max(xWallMillis, yWallMillis);
        return new double[] {firstWallMillis, secondWallMillis};
    }

    private PlayerStep stepBetween(long tickStartMillis, double fromMillis, double untilMillis) {
        Position startPosition = positionAfterMillis(fromMillis - tickStartMillis);
        Position endPosition = positionAfterMillis(untilMillis - tickStartMillis);
        return new PlayerStep(startPosition, endPosition, fromMillis, untilMillis);
    }

    private static double wallContactTimeMillis(long tickStartMillis, double coordinate, double velocity) {
        if (velocity == 0) return Double.POSITIVE_INFINITY;
        double wallCoordinate = velocity > 0 ? MAX : MIN;
        double secondsToWall = (wallCoordinate - coordinate) / velocity;
        return tickStartMillis + secondsToWall * MILLIS_PER_SECOND;
    }
}
