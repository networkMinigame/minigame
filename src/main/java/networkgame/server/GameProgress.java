package networkgame.server;

import networkgame.protocol.ClientMsg;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 게임 진행 단계와 전이 조건을 관리하는 모델이다.
 * 소켓과 화면에 의존하지 않으며, 실제 사용 시 DispatcherLoop 스레드에서만 변경한다.
 * 참가자 검증과 메시지 전송은 호출자가 담당한다.
 */
final class GameProgress {
    private GamePhase phase = GamePhase.LOBBY;
    private final Set<Long> pendingLoadSessionIds = new HashSet<>();

    boolean acceptsClientMessage(ClientMsg message) {
        return phase.acceptsClientMessage(message);
    }

    /** 이번 호출로 경기를 시작한 경우에만 true를 반환한다. */
    boolean startGameFromLobby() {
        if (phase != GamePhase.LOBBY) {
            return false;
        }
        phase = GamePhase.PLAYING;
        return true;
    }

    boolean tryBeginLoading(List<Long> participantSessionIds) {
        if (phase != GamePhase.LOBBY || participantSessionIds.isEmpty()) {
            return false;
        }

        pendingLoadSessionIds.addAll(participantSessionIds);
        phase = GamePhase.LOADING;
        return true;
    }

    /** 이번 완료로 경기가 시작됐을 때만 true를 반환합니다. */
    boolean recordLoadCompletion(long sessionId) {
        if (phase != GamePhase.LOADING || !pendingLoadSessionIds.remove(sessionId)) {
            return false;
        }

        if (!pendingLoadSessionIds.isEmpty()) {
            return false;
        }

        phase = GamePhase.PLAYING;
        return true;
    }

    GamePhase getPhase() {
        return phase;
    }
}
