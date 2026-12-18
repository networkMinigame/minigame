package networkgame.game.dodge;

import networkgame.game.dodge.DodgeArena.Position;

/** 플레이어가 일정한 속도로 직선 이동한 한 구간이다. */
record PlayerStep(Position from, Position to, double startMillis, double endMillis) {
    Position positionAt(double millis) {
        double duration = endMillis - startMillis;
        if (duration == 0) return from;
        double fraction = (millis - startMillis) / duration;
        return new Position(from.x() + (to.x() - from.x()) * fraction, from.y() + (to.y() - from.y()) * fraction);
    }
}
