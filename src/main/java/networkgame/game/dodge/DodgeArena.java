package networkgame.game.dodge;

import java.util.List;

public final class DodgeArena {
    public static final int GRID_SIZE = 5;

    public record Position(double x, double y) {}

    private static final List<Position> START_POSITIONS =
            List.of(new Position(1.5, 1.5), new Position(3.5, 3.5), new Position(3.5, 1.5), new Position(1.5, 3.5));

    private DodgeArena() {}

    public static List<Position> startingPositionsFor(int playerCount) {
        if (playerCount < 2 || playerCount > START_POSITIONS.size()) {
            throw new IllegalArgumentException("경기 참가자는 2~4명이어야 합니다.");
        }
        return START_POSITIONS.subList(0, playerCount);
    }
}
