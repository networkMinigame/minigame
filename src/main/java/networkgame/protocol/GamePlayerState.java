package networkgame.protocol;

/** 서버가 계산한 경기 논리 좌표와 방향, 무적 여부다. */
public record GamePlayerState(int id, double x, double y, Direction direction, boolean invulnerable) {
    public GamePlayerState(int id, double x, double y, Direction direction) {
        this(id, x, y, direction, false);
    }
}
