package networkgame.game;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;

/** 입력·갱신·상태 조회는 DispatcherLoop 스레드에서 호출한다. */
public interface MiniGame {
    void setPressedDirections(int playerId, Set<Direction> pressedDirections);

    /**
     * 이 경기가 지원하는 전용 입력이면 처리한다.
     *
     * @return 메시지 종류를 지원하면 실제 반영 여부와 관계없이 true, 지원하지 않으면 false
     */
    default boolean handleGameSpecificInput(int playerId, ClientMsg message) {
        return false;
    }

    /** 지난 갱신 이후 경과 시간(밀리초)만큼 게임을 진행한다. */
    void updateGame(long elapsedMillis);

    /** 현재 참가자 이동 상태의 변경 불가능한 스냅샷을 반환한다. */
    List<GamePlayerState> playerMoveStates();

    /** START에 실을 참가자 정보와 현재 위치의 변경 불가능한 목록을 반환한다. */
    List<GamePlayerInfo> startingPlayers();

    /** START를 보낸 직후 한 번만 전달할 추가 메시지다. */
    default List<ServerMsg> messagesAfterStart() {
        return List.of();
    }

    /** 이동 상태에 이어 같은 주기에 전달할 추가 메시지다. */
    default List<ServerMsg> periodicMessages() {
        return List.of();
    }

    /** 이번 주기의 퇴장을 반영한 뒤 호출한다. 종료 조건을 충족하면 결과를 확정해 반환한다. */
    Optional<ServerMsg.GameResult> resultIfReady();

    void participantLeftWhileLoading(int playerId);

    void participantLeftWhilePlaying(int playerId);
}
