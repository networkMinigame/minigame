package networkgame.server.game;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;

/** 결과 단계에서 진행하는 한 회차의 투표. DispatcherLoop가 퇴장과 응답 만료를 모두 처리한 뒤 판정한다. */
final class ContinuePoll {
    enum Decision {
        WAIT,
        CONTINUE,
        RETURN_TO_LOBBY
    }

    private static final int TIMEOUT_SECONDS = 15;
    private final long loadingId;
    private final long startedMillis;
    private final Set<Long> voters;
    private final Set<Long> agreed = new HashSet<>();
    private boolean declined;

    ContinuePoll(long loadingId, List<Long> sessionIds, long nowMillis) {
        this.loadingId = loadingId;
        this.startedMillis = nowMillis;
        this.voters = Set.copyOf(sessionIds);
    }

    ServerMsg.ContinueRequest request() {
        return new ServerMsg.ContinueRequest(loadingId, TIMEOUT_SECONDS);
    }

    void vote(long sessionId, ClientMsg.ContinueVote vote) {
        if (declined || vote.loadingId() != loadingId || !voters.contains(sessionId) || agreed.contains(sessionId)) {
            return;
        }
        if (vote.agree()) {
            agreed.add(sessionId);
        } else {
            declined = true;
        }
    }

    Decision decision(List<Long> joined, long nowMillis) {
        if (declined
                || joined.size() != voters.size()
                || !voters.containsAll(joined)
                || nowMillis - startedMillis >= TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS)) {
            return Decision.RETURN_TO_LOBBY;
        }
        return agreed.equals(voters) ? Decision.CONTINUE : Decision.WAIT;
    }
}
