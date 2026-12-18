package networkgame.game.dodge;

import networkgame.game.dodge.DodgeArena.Position;
import networkgame.game.dodge.DogWaves.Dog;

/** 같은 시간 동안 직선으로 움직이는 플레이어와 강아지의 접촉을 판정한다. */
final class DogCollision {
    private static final double DOG_RADIUS = 0.3;
    private static final double CONTACT_DISTANCE = DodgeArena.PLAYER_RADIUS + DOG_RADIUS;
    private static final double ROUNDING_TOLERANCE = 1e-12;

    private DogCollision() {}

    /** 경기 시각(밀리초) 기준으로 돌진 시작부터 반대 경계에 닿을 때까지만 검사한다. */
    static boolean collidesWithPlayer(
            Dog dog, double startMillis, double endMillis, Position playerStart, Position playerEnd) {
        double launchMillis = (double) dog.chargeStartMillis();
        double exitMillis = launchMillis + DodgeArena.GRID_SIZE * 1000.0 / dog.cellsPerSecond();
        double fromMillis = Math.max(startMillis, launchMillis);
        double untilMillis = Math.min(endMillis, exitMillis);
        if (fromMillis > untilMillis) return false;

        double duration = endMillis - startMillis;
        Position start = interpolate(playerStart, playerEnd, fromMillis - startMillis, duration);
        Position end = interpolate(playerStart, playerEnd, untilMillis - startMillis, duration);
        Position relativeStart = relativePosition(start, dog, fromMillis);
        Position relativeEnd = relativePosition(end, dog, untilMillis);
        return isWithinCollisionDistance(relativeStart, relativeEnd);
    }

    private static Position interpolate(Position start, Position end, double elapsed, double duration) {
        if (duration == 0) return start;
        double fraction = elapsed / duration;
        return new Position(start.x() + (end.x() - start.x()) * fraction, start.y() + (end.y() - start.y()) * fraction);
    }

    private static Position relativePosition(Position player, Dog dog, double timeMillis) {
        double distance = (timeMillis - dog.chargeStartMillis()) * dog.cellsPerSecond() / 1000.0;
        Position center = dog.positionAtDistance(distance);
        return new Position(player.x() - center.x(), player.y() - center.y());
    }

    /** 강아지를 원점으로 보면 가장 가까운 순간의 상대 거리가 두 캐릭터 사이의 최소 거리다. */
    private static boolean isWithinCollisionDistance(Position start, Position end) {
        double dx = end.x() - start.x();
        double dy = end.y() - start.y();
        double ratio = closestPointRatio(start, dx, dy);
        double closestX = start.x() + ratio * dx;
        double closestY = start.y() + ratio * dy;
        double minimumDistance = Math.hypot(closestX, closestY);
        return minimumDistance <= CONTACT_DISTANCE + ROUNDING_TOLERANCE;
    }

    /** 원점에서 이동 경로에 내린 수선의 발을 구간 안으로 제한한다. 0은 출발점, 1은 도착점이다. */
    private static double closestPointRatio(Position start, double dx, double dy) {
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) return 0;

        double projection = -(start.x() * dx + start.y() * dy);
        return Math.clamp(projection / lengthSquared, 0.0, 1.0);
    }
}
