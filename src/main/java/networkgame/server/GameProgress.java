package networkgame.server;

import java.util.List;
import networkgame.protocol.ClientMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 진행 단계는 DispatcherLoop 스레드에서만 변경한다. */
final class GameProgress {
    private static final Logger log = LoggerFactory.getLogger(GameProgress.class);
    private static final long LOADING_TIMEOUT_MILLIS = 10_000;

    private GamePhase phase = GamePhase.LOBBY;
    private long lastLoadingId;
    private LoadingRound loadingRound;
    private long loadingStartedMillis;

    GamePhase phase() {
        return phase;
    }

    boolean acceptsClientMessage(ClientMsg message) {
        return phase.acceptsClientMessage(message);
    }

    long getLastLoadingId() {
        return lastLoadingId;
    }

    LoadingRound startLoadingFromLobby(List<Long> participantSessionIds, long nowMillis) {
        if (!isInLobby()) {
            return null;
        }
        loadingRound = new LoadingRound(lastLoadingId + 1, participantSessionIds);
        lastLoadingId = loadingRound.getLoadingId();
        loadingStartedMillis = nowMillis;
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

    boolean cancelLoadingIfTimedOut(long nowMillis) {
        if (!isLoadingTimedOut(nowMillis)) {
            return false;
        }
        log.warn("로딩 시간 초과로 취소 LOADING -> LOBBY loadingId={}", lastLoadingId);
        returnToLobby();
        return true;
    }

    boolean cancelLoadingIfParticipantLeft(long sessionId) {
        if (!isLoadingParticipant(sessionId)) {
            return false;
        }
        log.info("로딩 취소 LOADING -> LOBBY loadingId={} leftSessionId={}", lastLoadingId, sessionId);
        returnToLobby();
        return true;
    }

    private void returnToLobby() {
        phase = GamePhase.LOBBY;
        loadingRound = null;
    }

    private boolean isInLobby() {
        return phase == GamePhase.LOBBY;
    }

    private boolean isLoading() {
        return phase == GamePhase.LOADING;
    }

    private boolean isLoadingTimedOut(long nowMillis) {
        return isLoading() && nowMillis - loadingStartedMillis >= LOADING_TIMEOUT_MILLIS;
    }

    private boolean isLoadingParticipant(long sessionId) {
        return isLoading() && loadingRound.hasParticipant(sessionId);
    }
}
