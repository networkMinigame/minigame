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
    static boolean collidesWithPlayer(Dog dog, PlayerStep step) {
        double fromMillis = Math.max(step.startMillis(), dog.chargeStartMillis());
        double untilMillis = Math.min(step.endMillis(), dog.chargeEndMillis());
        if (fromMillis > untilMillis) return false;

        Position relativeStart = relativeToDog(step, dog, fromMillis);
        Position relativeEnd = relativeToDog(step, dog, untilMillis);
        return closestDistanceToOrigin(relativeStart, relativeEnd) <= CONTACT_DISTANCE + ROUNDING_TOLERANCE;
    }

    private static Position relativeToDog(PlayerStep step, Dog dog, double millis) {
        Position player = step.positionAt(millis);
        Position center = dog.centerAt(millis);
        return new Position(player.x() - center.x(), player.y() - center.y());
    }

    /** 강아지를 원점으로 보면 가장 가까운 순간의 상대 거리가 두 캐릭터 사이의 최소 거리다. */
    private static double closestDistanceToOrigin(Position start, Position end) {
        double dx = end.x() - start.x();
        double dy = end.y() - start.y();
        double ratio = closestPointRatio(start, dx, dy);
        double closestX = start.x() + ratio * dx;
        double closestY = start.y() + ratio * dy;
        return Math.hypot(closestX, closestY);
    }

    /** 원점에서 이동 경로에 내린 수선의 발을 구간 안으로 제한한다. 0은 출발점, 1은 도착점이다. */
    private static double closestPointRatio(Position start, double dx, double dy) {
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) return 0;

        double projection = -(start.x() * dx + start.y() * dy);
        return Math.clamp(projection / lengthSquared, 0.0, 1.0);
    }
}
