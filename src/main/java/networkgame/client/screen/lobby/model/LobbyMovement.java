package networkgame.client.screen.lobby.model;

import java.util.Set;
import networkgame.lobby.LobbyWalkArea;
import networkgame.protocol.Direction;

/**
 * 눌린 방향키로 한 프레임 뒤 내 고양이의 위치·방향을 계산한다.
 * <p>Swing·{@link LobbyState}를 모르는 순수 계산이라 창 없이 테스트할 수 있다.
 */
public final class LobbyMovement {
    // 한 프레임(16ms)에 움직이는 거리, 지도 픽셀 단위라 초당 약 300px이다.
    static final double STEP = 5;

    private final LobbyWalkArea lobbyWalkArea;

    public LobbyMovement(LobbyWalkArea lobbyWalkArea) {
        this.lobbyWalkArea = lobbyWalkArea;
    }

    public Player moveOneFrame(Player player, Set<Direction> pressed) {
        Offset offset = Offset.fromPressedDirections(pressed);
        if (offset.isZero()) {
            return player.stop();
        }

        return moveWithBounds(player, offset);
    }

    private Player moveWithBounds(Player player, Offset offset) {
        double step = STEP / offset.length();
        double x = lobbyWalkArea.clampX(player.x() + offset.dx() * step);
        double y = lobbyWalkArea.clampY(player.y() + offset.dy() * step);

        return player.moveTo(x, y, offset.facing());
    }

    private record Offset(int dx, int dy) {

        static Offset fromPressedDirections(Set<Direction> pressedDirections) {
            int dx = 0;
            int dy = 0;
            for (Direction direction : pressedDirections) {
                dx += direction.dx();
                dy += direction.dy();
            }
            return new Offset(dx, dy);
        }

        boolean isZero() {
            return dx == 0 && dy == 0;
        }

        // 대각선이면 √2라서, 이 값으로 나누면 상하좌우로 갈 때와 같은 속도가 된다.
        double length() {
            return Math.hypot(dx, dy);
        }

        // 대각선으로 갈 때는 좌우 방향 그림을 쓴다.
        Direction facing() {
            if (dx != 0) {
                return dx < 0 ? Direction.LEFT : Direction.RIGHT;
            }
            return dy < 0 ? Direction.UP : Direction.DOWN;
        }
    }
}
