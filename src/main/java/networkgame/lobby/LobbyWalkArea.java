package networkgame.lobby;


/**
 * 로비 지도에서 고양이 발밑 가운데가 이동할 수 있는 범위입니다.
 */
public final class LobbyWalkArea {

    // 1672x941 지도에서 고양이와 머리 위 이름표가 화면 안에 들어오는 범위다.
    private static final double MIN_X = 52;
    private static final double MAX_X = 1620;
    private static final double MIN_Y = 136;
    private static final double MAX_Y = 941;

    private static final LobbyWalkArea STANDARD = new LobbyWalkArea();

    public LobbyWalkArea() {
    }

    public static LobbyWalkArea standard() {
        return STANDARD;
    }

    public boolean contains(double x, double y) {
        return x >= MIN_X && x <= MAX_X && y >= MIN_Y && y <= MAX_Y;
    }

    /** 이동 범위가 사각형이므로 양 끝 점이 안에 있으면 기 사이도 통과할 수 있다. */
    public boolean canMove(double fromX, double fromY, double toX, double toY) {
        return contains(fromX, fromY) && contains(toX, toY);
    }

    public double clampX(double x) {
        return Math.clamp(x, MIN_X, MAX_X);
    }

    public double clampY(double y) {
        return Math.clamp(y, MIN_Y, MAX_Y);
    }
}
