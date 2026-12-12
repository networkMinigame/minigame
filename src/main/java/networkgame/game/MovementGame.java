package networkgame.game;

import java.util.Set;
import networkgame.protocol.Direction;

/** 플레이어의 방향 이동 입력을 받는 게임이다. */
public interface MovementGame extends MiniGame {
    void setPressedDirections(int playerId, Set<Direction> pressedDirections);
}
