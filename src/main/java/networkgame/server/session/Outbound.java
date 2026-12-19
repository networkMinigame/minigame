package networkgame.server.session;

import java.util.List;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;

/** 판단 시점에 받는 사람을 정해 둔 보낼 메시지다. SessionManager.deliver가 전송한다. */
public sealed interface Outbound {
    record Send(List<Long> sessionIds, ServerMsg serverMsg) implements Outbound {
        public Send {
            sessionIds = List.copyOf(sessionIds);
        }

        public static Send to(long sessionId, ServerMsg message) {
            return new Send(List.of(sessionId), message);
        }
    }

    record Reject(long sessionId, RejectReason rejectReason) implements Outbound {}

    record Close(long sessionId) implements Outbound {}
}
