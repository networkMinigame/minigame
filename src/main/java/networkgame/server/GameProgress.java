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

    private boolean isInLobby() {
        return phase == GamePhase.LOBBY;
    }

    private boolean isLoading() {
        return phase == GamePhase.LOADING;
    }
}
