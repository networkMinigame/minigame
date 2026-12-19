package networkgame.server.session;

import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;

/** 실제 Reader의 큐 등록과 Dispatcher의 전송 횟수만 관찰한다. */
public final class TrialSession extends Session {
    private final Semaphore received = new Semaphore(0);
    private int pending;

    public TrialSession(Socket socket, long id, SessionManager sessions) {
        super(socket, id, sessions);
    }

    @Override
    void receive(ClientMsg message) {
        super.receive(message);
        received.release();
    }

    public void awaitInput() throws IOException, InterruptedException {
        if (!received.tryAcquire(2, TimeUnit.SECONDS)) {
            throw new IOException("Reader가 메시지를 수신하지 못했습니다.");
        }
    }

    @Override
    public void send(ServerMsg message) {
        super.send(message);
        pending++;
    }

    public int takePendingCount() {
        int count = pending;
        pending = 0;
        return count;
    }
}
