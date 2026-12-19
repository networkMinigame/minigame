package networkgame.server.session;

import java.io.IOException;
import java.net.Socket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class SessionHandler implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(SessionHandler.class);

    protected final Session session;
    protected final Socket socket;

    protected SessionHandler(Session session, Socket socket) {
        this.session = session;
        this.socket = socket;
    }

    @Override
    public final void run() {
        try {
            handle();
        } catch (IOException e) {
            if (!socket.isClosed()) {
                log.warn(
                        "연결 끊김 sessionId={} handler={}",
                        session.getSessionId(),
                        getClass().getSimpleName(),
                        e);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            session.close();
        }
    }

    protected abstract void handle() throws IOException, InterruptedException;
}
