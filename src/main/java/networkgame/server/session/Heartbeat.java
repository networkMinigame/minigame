package networkgame.server.session;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import networkgame.protocol.ServerMsg;

/** 입장한 세션에 PING을 보내고 응답이 끊긴 세션을 찾는다. DispatcherLoop 스레드에서만 사용한다. */
public final class Heartbeat {
    static final long PING_INTERVAL_MILLIS = 3_000;
    static final long RESPONSE_TIMEOUT_MILLIS = 10_000;

    // 입장 순서대로 PING을 보내려고 LinkedHashMap을 쓴다.
    private final Map<Long, Long> lastResponseMillisBySession = new LinkedHashMap<>();
    private Long lastPingMillis;

    /** 입장한 시각을 첫 응답 대기의 기준으로 삼는다. */
    public void watch(long sessionId, long nowMillis) {
        lastResponseMillisBySession.put(sessionId, nowMillis);
    }

    /**
     * PONG을 처리한 서버 시각을 응답 시각으로 기록한다. PONG의 t는 PING 전송 시각이므로 쓰지 않는다.
     * 입장 전이거나 이미 퇴장한 세션의 PONG은 무시한다.
     */
    public void recordPong(long sessionId, long nowMillis) {
        lastResponseMillisBySession.replace(sessionId, nowMillis);
    }

    public void forget(long sessionId) {
        lastResponseMillisBySession.remove(sessionId);
    }

    /** 마지막 응답 뒤 10초가 지난 세션이다. 호출한 쪽이 연결을 닫고 퇴장시킨다. */
    public List<Long> timedOutSessionIds(long nowMillis) {
        return lastResponseMillisBySession.entrySet().stream()
                .filter(entry -> nowMillis - entry.getValue() >= RESPONSE_TIMEOUT_MILLIS)
                .map(Map.Entry::getKey)
                .toList();
    }

    /** 첫 호출 시각을 기준으로 3초마다 입장한 세션에 PING을 보낸다. 지연된 주기를 몰아서 보내지 않는다. */
    public List<Outbound> pingIfDue(long nowMillis) {
        if (lastPingMillis == null) {
            lastPingMillis = nowMillis;
            return List.of();
        }
        if (nowMillis - lastPingMillis < PING_INTERVAL_MILLIS) {
            return List.of();
        }

        lastPingMillis = nowMillis;
        if (lastResponseMillisBySession.isEmpty()) {
            return List.of();
        }
        List<Long> recipients = List.copyOf(lastResponseMillisBySession.keySet());
        return List.of(new Outbound.Send(recipients, new ServerMsg.Ping(nowMillis)));
    }
}
