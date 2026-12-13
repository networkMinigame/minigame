package networkgame.game;

import java.util.List;
import java.util.Set;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;

/** 입력·갱신·상태 조회는 DispatcherLoop 스레드에서 호출한다. */
public interface MiniGame {
    void setPressedDirections(int playerId, Set<Direction> pressedDirections);

    /** 지난 갱신 이후 경과 시간(밀리초)만큼 게임을 진행한다. */
    void updateGame(long elapsedMillis);

    /** 현재 참가자 이동 상태의 변경 불가능한 스냅샷을 반환한다. */
    List<GamePlayerState> playerMoveStates();
}
