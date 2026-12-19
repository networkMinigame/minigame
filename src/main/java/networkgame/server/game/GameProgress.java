package networkgame.server.game;

import java.util.Collection;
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

    long lastLoadingId() {
        return lastLoadingId;
    }

    boolean acceptsClientMessage(ClientMsg message) {
        return phase.acceptsClientMessage(message);
    }

    LoadingRound startLoadingFromLobby(List<Long> participantSessionIds, long nowMillis) {
        if (!isInLobby()) {
            return null;
        }
        return beginLoading(participantSessionIds, nowMillis);
    }

    LoadingRound startLoadingFromResult(List<Long> participantSessionIds, long nowMillis) {
        if (phase != GamePhase.RESULT) {
            throw new IllegalStateException("결과 단계에서만 다음 경기를 준비할 수 있습니다.");
        }
        return beginLoading(participantSessionIds, nowMillis);
    }

    private LoadingRound beginLoading(List<Long> participantSessionIds, long nowMillis) {
        GamePhase previousPhase = phase;
        loadingRound = new LoadingRound(lastLoadingId + 1, participantSessionIds, nowMillis);
        lastLoadingId = loadingRound.getLoadingId();
        phase = GamePhase.LOADING;
        log.info("단계 전환 {} -> LOADING loadingId={}", previousPhase, lastLoadingId);
        return loadingRound;
    }

    void markReady(long sessionId, long completedLoadingId) {
        if (!isLoading()) {
            return;
        }
        loadingRound.markReady(sessionId, completedLoadingId);
    }

    /** 전원 준비와 최소 로딩 시간을 모두 채웠으면 PLAYING으로 바꾼다. */
    boolean startIfLoaded(long nowMillis) {
        if (!isLoadingDone(nowMillis)) {
            return false;
        }
        phase = GamePhase.PLAYING;
        loadingRound = null;
        log.info("단계 전환 LOADING -> PLAYING loadingId={}", lastLoadingId);
        return true;
    }

    /** 진행 중인 경기를 종료하고 결과 단계로 전환한다. */
    void enterResultPhase() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.RESULT;
            log.info("단계 전환 PLAYING -> RESULT loadingId={}", lastLoadingId);
        }
    }

    /** 퇴장으로 비어 있는 경기나 결과 단계를 마치고 다음 입장을 허용한다. */
    void returnToLobbyAfterMatch() {
        log.info("단계 전환 {} -> LOBBY loadingId={}", phase, lastLoadingId);
        phase = GamePhase.LOBBY;
    }

    /** START 직전에 참가자가 입장자 목록에서 빠졌으면 취소한다. 로딩을 마치기 전에는 확인하지 않는다. */
    LoadingRound cancelLoadingIfParticipantMissing(long nowMillis, Collection<Long> joinedSessionIds) {
        if (!isLoadingDone(nowMillis)) {
            return null;
        }
        if (loadingRound.hasAllParticipantsIn(joinedSessionIds)) {
            return null;
        }
        log.warn("START 직전 참가자 없음으로 취소 LOADING -> LOBBY loadingId={}", lastLoadingId);
        return cancelLoading();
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

    private boolean isLoadingDone(long nowMillis) {
        return isLoading() && loadingRound.isAllReady() && loadingRound.hasReachedMinimumDuration(nowMillis);
    }

    private boolean isInLobby() {
        return phase == GamePhase.LOBBY;
    }

    private boolean isLoading() {
        return phase == GamePhase.LOADING;
    }
}
