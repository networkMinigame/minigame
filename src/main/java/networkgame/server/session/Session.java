package networkgame.server.session;

import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import networkgame.server.SessionManager;

import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 클라이언트 연결 하나의 소켓, Reader·Writer 스레드, 응답 큐를 관리한다. */
public class Session {
    private static final Logger log = LoggerFactory.getLogger(Session.class);

    private final Socket socket;
    private final long sessionId;
    private final SessionManager sessionManager;
    private final BlockingQueue<ServerMsg> sendQueue = new LinkedBlockingQueue<>();
    private final Thread readThread;
    private final Thread writeThread;
    private final AtomicBoolean closed = new AtomicBoolean();

    /**
     * 연결을 맡을 Reader와 Writer를 구성한다. start()에서 세션을 등록한 뒤 작업 스레드를 시작한다.
     *
     * @param socket 서버가 수락한 클라이언트 소켓
     * @param sessionId 서버가 이 세션에 부여한 식별자
     * @param sessionManager 이 세션을 등록할 연결 관리자
     */
    public Session(Socket socket, long sessionId, SessionManager sessionManager) {
        this.socket = socket;
        this.sessionId = sessionId;
        this.sessionManager = sessionManager;
        this.readThread = new Thread(new ReadHandler(this, socket), "readHandler-" + socket.getPort());
        this.writeThread = new Thread(new WriteHandler(this, socket, sendQueue), "writeHandler-" + socket.getPort());

    }

    /** 관리자에 자신을 등록한 뒤 Reader와 Writer를 한 번 시작한다. */
    public void start() {
        sessionManager.register(sessionId, this);
        log.info("세션 연결 sessionId={} 원격={}", sessionId, socket.getRemoteSocketAddress());
        writeThread.start();
        readThread.start();
    }

    /** Writer가 전송할 응답을 세션의 큐에 넣는다. */
    public void send(ServerMsg message) {
        sendQueue.add(message);
    }

    /** 이 연결의 Reader가 읽은 메시지를 SessionManager의 공용 수신 큐에 전달한다. */
    void receive(ClientMsg message) {
        sessionManager.receive(sessionId, message);
    }

    long getSessionId() {
        return sessionId;
    }

    /** Reader의 마지막 수신 메시지 뒤에 퇴장 이벤트를 등록한다. */
    void readerFinished() {
        sessionManager.leave(sessionId);
    }

    /**
     * 소켓을 닫고 응답 큐에서 대기 중인 Writer를 깨운다.
     * Reader와 Writer가 동시에 호출해도 소켓 정리는 한 번만 실행한다.
     */
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }

        // 소켓을 닫으면 그 소켓의 입출력 스트림도 닫히고, readLine()·write()에 막힌 스레드가 예외로 깨어난다.
        try {
            socket.close();
        } catch (IOException e) {
            log.warn("소켓 닫기 실패", e);
        }

        // sendQueue.take()에서 기다리는 Writer는 소켓을 닫아도 안 깨어나서 interrupt로 깨운다.
        writeThread.interrupt();

        log.info("세션 종료 sessionId={} 원격={}", sessionId, socket.getRemoteSocketAddress());
    }
}
