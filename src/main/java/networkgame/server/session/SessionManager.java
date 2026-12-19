package networkgame.server.session;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** JOIN 전 연결까지 추적하며 응답 전달과 전체 종료를 담당한다. */
public final class SessionManager {
    private static final Logger log = LoggerFactory.getLogger(SessionManager.class);

    /** 수신 메시지와 연결 종료를 동일한 큐에 담는 서버 내부 이벤트다. */
    public sealed interface Event {
        record Received(long sessionId, ClientMsg clientMsg) implements Event {}

        record Leave(long sessionId) implements Event {}
    }

    private final BlockingQueue<Event> receiveQueue = new LinkedBlockingQueue<>();

    /** Reader가 읽은 메시지를 세션 식별자와 함께 공용 수신 큐에 넣는다. */
    public void receive(long sessionId, ClientMsg message) {
        receiveQueue.add(new Event.Received(sessionId, message));
    }

    /** Reader가 마지막 수신 메시지를 넣은 뒤 퇴장 이벤트를 등록한다. */
    public void leave(long sessionId) {
        receiveQueue.add(new Event.Leave(sessionId));
    }

    /** DispatcherLoop가 가장 먼저 등록된 이벤트를 꺼낸다. 큐가 비어 있으면 null이다. */
    public Event pollEvent() {
        return receiveQueue.poll();
    }

    private final ConcurrentHashMap<Long, Session> sessions = new ConcurrentHashMap<>();

    /** Acceptor가 Reader 시작 전에 세션을 등록한다. */
    public void register(long sessionId, Session session) {
        sessions.put(sessionId, session);
    }

    /** 종료된 연결을 전송 대상에서 제거한다. */
    public void remove(long sessionId) {
        sessions.remove(sessionId);
    }

    /** 등록된 세션에만 전달하고 이미 제거된 연결은 건너뛴다. 연결 종료가 실패해도 기록만 하고 다음 전달을 막지 않는다. */
    public void deliver(Outbound outbound) {
        switch (outbound) {
            case Outbound.Send(List<Long> sessionIds, ServerMsg message) -> {
                for (long sessionId : sessionIds) {
                    send(sessionId, message);
                }
            }
            case Outbound.Reject(long sessionId, RejectReason reason) -> reject(sessionId, reason);
            case Outbound.Close(long sessionId) -> closeSession(sessionId);
        }
    }

    private void closeSession(long sessionId) {
        Session session = sessions.get(sessionId);
        if (session == null) {
            return;
        }
        try {
            session.close();
        } catch (RuntimeException e) {
            log.warn("세션 종료 실패 sessionId={}", sessionId, e);
        }
    }

    /** 전체 종료를 위해 연결 등록은 유지한다. Writer는 거절 응답을 보낸 뒤 연결을 닫는다. */
    private void reject(long sessionId, RejectReason reason) {
        Session session = sessions.get(sessionId);
        if (session != null) {
            log.info("입장 거절 sessionId={} reason={}", sessionId, reason);
            session.send(new ServerMsg.Reject(reason));
        }
    }

    /** 등록 여부를 확인한다. 거절 뒤 큐에 남은 요청은 처리하지 않는다. */
    public boolean contains(long sessionId) {
        return sessions.containsKey(sessionId);
    }

    private void send(long sessionId, ServerMsg message) {
        Session session = sessions.get(sessionId);
        if (session != null) {
            session.send(message);
        }
    }

    /**
     * 모든 세션의 소켓을 닫고 Writer에 인터럽트를 요청한다.
     * Server가 새 연결 등록을 차단한 뒤 호출한다. 각 세션의 실패를 기록하고 다음 세션을 정리한다.
     *
     * @return 모든 세션의 종료 요청에 성공했으면 true
     */
    public boolean closeAll() {
        boolean success = true;
        for (var entry : List.copyOf(sessions.entrySet())) {
            try {
                entry.getValue().close();
            } catch (RuntimeException e) {
                success = false;
                log.warn("세션 종료 실패 sessionId={}", entry.getKey(), e);
            }
        }
        return success;
    }
}
