package networkgame.protocol;

/** lane은 0부터 시작하는 행 또는 열, x와 y는 경기장 왼쪽 위를 기준으로 한 칸 단위 좌표다. */
public record DogState(long id, Direction direction, int lane, Phase phase, double x, double y) {
    public enum Phase {
        WARNING,
        CHARGING
    }
}
