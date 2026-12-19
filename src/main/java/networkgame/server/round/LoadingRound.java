package networkgame.server.round;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import networkgame.protocol.LoadingTiming;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class LoadingRound {
    private static final Logger log = LoggerFactory.getLogger(LoadingRound.class);
    private static final long TIMEOUT_MILLIS = 10_000;

    private final long loadingId;
    private final List<Long> participantSessionIds;
    private final Set<Long> pendingSessionIds;
    private final long startedMillis;

    LoadingRound(long loadingId, List<Long> participantSessionIds, long startedMillis) {
        if (participantSessionIds.isEmpty()) {
            throw new IllegalArgumentException("로딩 참가자가 필요합니다.");
        }

        this.loadingId = loadingId;
        this.participantSessionIds = List.copyOf(participantSessionIds);
        this.pendingSessionIds = new HashSet<>(this.participantSessionIds);
        this.startedMillis = startedMillis;

        log.info("로딩 회차 생성 loadingId={} participants={}", loadingId, this.participantSessionIds);
    }

    long getLoadingId() {
        return loadingId;
    }

    List<Long> getParticipantSessionIds() {
        return participantSessionIds;
    }

    boolean hasParticipant(long sessionId) {
        return participantSessionIds.contains(sessionId);
    }

    boolean hasTimedOut(long nowMillis) {
        return nowMillis - startedMillis >= TIMEOUT_MILLIS;
    }

    boolean hasReachedMinimumDuration(long nowMillis) {
        return nowMillis - startedMillis >= LoadingTiming.MIN_LOADING_MILLIS;
    }

    boolean isAllReady() {
        return pendingSessionIds.isEmpty();
    }

    boolean hasAllParticipantsIn(Collection<Long> joinedSessionIds) {
        return joinedSessionIds.containsAll(participantSessionIds);
    }

    void markReady(long sessionId, long completedLoadingId) {
        if (!isCurrentRound(completedLoadingId)) {
            log.debug(
                    "다른 회차의 준비 완료 무시 sessionId={} receivedLoadingId={} currentLoadingId={}",
                    sessionId,
                    completedLoadingId,
                    loadingId);
            return;
        }

        boolean newlyCompleted = pendingSessionIds.remove(sessionId);
        if (!newlyCompleted) {
            log.debug("중복 또는 비참가자의 준비 완료 무시 loadingId={} sessionId={}", loadingId, sessionId);
            return;
        }

        log.info(
                "참가자 준비 완료 loadingId={} sessionId={} remainingCount={}",
                loadingId,
                sessionId,
                pendingSessionIds.size());
    }

    private boolean isCurrentRound(long completedLoadingId) {
        return completedLoadingId == loadingId;
    }
}
