package networkgame.server;

import java.util.List;
import networkgame.protocol.ClientMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 진행 단계는 DispatcherLoop 스레드에서만 변경한다. */
final class GameProgress {
    private static final Logger log = LoggerFactory.getLogger(GameProgress.class);

    private GamePhase phase = GamePhase.LOBBY;
    private long lastLoadingId;
    private LoadingRound loadingRound;

    GamePhase phase() {
        return phase;
    }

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

    LoadingRound startLoadingFromLobby(List<Long> participantSessionIds) {
        if (!isInLobby()) {
            return null;
        }
        loadingRound = new LoadingRound(lastLoadingId + 1, participantSessionIds);
        lastLoadingId = loadingRound.getLoadingId();
        phase = GamePhase.LOADING;
        log.info("단계 전환 LOBBY -> LOADING loadingId={}", lastLoadingId);
        return loadingRound;
    }

    boolean markReadyAndStartIfAllReady(long sessionId, long completedLoadingId) {
        if (!isLoading()) {
            return false;
        }
        boolean allReady = loadingRound.markReadyAndCheckAllReady(sessionId, completedLoadingId);
        if (!allReady) {
            return false;
        }
        phase = GamePhase.PLAYING;
        loadingRound = null;
        log.info("단계 전환 LOADING -> PLAYING loadingId={}", completedLoadingId);
        return true;
    }

    boolean cancelLoadingIfParticipantLeft(long sessionId) {
        if (!isLoadingParticipant(sessionId)) {
            return false;
        }
        log.info("로딩 취소 LOADING -> LOBBY loadingId={} leftSessionId={}", lastLoadingId, sessionId);
        phase = GamePhase.LOBBY;
        loadingRound = null;
        return true;
    }

    private boolean isInLobby() {
        return phase == GamePhase.LOBBY;
    }

    private boolean isLoading() {
        return phase == GamePhase.LOADING;
    }

    private boolean isLoadingParticipant(long sessionId) {
        return isLoading() && loadingRound.hasParticipant(sessionId);
    }
}
