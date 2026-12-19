package networkgame.protocol;

/** 서버가 계산한 위치, 방향과 피격 상태다. 목숨을 사용하지 않는 경기는 0과 false를 보낸다. */
public record GamePlayerState(int id, double x, double y, Direction direction, int lives, boolean invulnerable) {
    public GamePlayerState(int id, double x, double y, Direction direction) {
        this(id, x, y, direction, 0, false);
    }
}
