package networkgame.game;

import java.util.Set;
import networkgame.protocol.Direction;

/** 입력과 게임 갱신은 DispatcherLoop 스레드에서 호출한다. */
public interface MiniGame {
    void setPressedDirections(int playerId, Set<Direction> pressedDirections);

    /** 지난 갱신 이후 경과 시간(밀리초)만큼 게임을 진행한다. */
    void updateGame(long elapsedMillis);
}
