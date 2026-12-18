package networkgame.game.dodge;

import java.util.List;

public final class DodgeArena {
    public static final int GRID_SIZE = 5;
    public static final int INITIAL_LIVES = 3;
    public static final int MIN_PLAYERS = 2;
    public static final double PLAYER_RADIUS = 0.3;

    public record Position(double x, double y) {}

    private static final List<Position> START_POSITIONS =
            List.of(new Position(1.5, 1.5), new Position(3.5, 3.5), new Position(3.5, 1.5), new Position(1.5, 3.5));

    private DodgeArena() {}

    public static boolean canStartWith(int playerCount) {
        return playerCount >= MIN_PLAYERS && playerCount <= START_POSITIONS.size();
    }

    public static List<Position> startingPositionsFor(int playerCount) {
        if (!canStartWith(playerCount)) {
            throw new IllegalArgumentException("경기 참가자는 2~4명이어야 합니다.");
        }
        return START_POSITIONS.subList(0, playerCount);
    }
}
