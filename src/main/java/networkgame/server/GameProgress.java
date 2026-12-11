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

    LoadingRound startLoadingFromLobby(List<Long> participantSessionIds, long nowMillis) {
        if (!isInLobby()) {
            return null;
        }
        loadingRound = new LoadingRound(lastLoadingId + 1, participantSessionIds, nowMillis);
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

    LoadingRound cancelLoadingIfParticipantLeft(long sessionId) {
        if (!isLoadingParticipant(sessionId)) {
            return null;
        }
        log.info("로딩 취소 LOADING -> LOBBY loadingId={} leftSessionId={}", lastLoadingId, sessionId);
        return cancelLoading();
    }

    LoadingRound cancelLoadingIfTimedOut(long nowMillis) {
        if (!isLoadingTimedOut(nowMillis)) {
            return null;
        }
        log.warn("로딩 시간 초과로 취소 LOADING -> LOBBY loadingId={}", lastLoadingId);
        return cancelLoading();
    }

    private LoadingRound cancelLoading() {
        LoadingRound cancelledRound = loadingRound;
        phase = GamePhase.LOBBY;
        loadingRound = null;
        return cancelledRound;
    }

    private boolean isLoadingParticipant(long sessionId) {
        return isLoading() && loadingRound.hasParticipant(sessionId);
    }

    private boolean isLoadingTimedOut(long nowMillis) {
        return isLoading() && loadingRound.hasTimedOut(nowMillis);
    }

    private boolean isInLobby() {
        return phase == GamePhase.LOBBY;
    }

    private boolean isLoading() {
        return phase == GamePhase.LOADING;
    }
}
