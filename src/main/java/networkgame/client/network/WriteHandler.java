package networkgame.client.network;

import static java.nio.charset.StandardCharsets.*;
import static networkgame.protocol.MessageCodec.encode;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import networkgame.protocol.ClientMsg;
import networkgame.util.MessageLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class WriteHandler implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(WriteHandler.class);

    private final Client client;
    private final Socket socket;
    private final BlockingQueue<ClientMsg> sendQueue;

    WriteHandler(Client client, Socket socket, BlockingQueue<ClientMsg> sendQueue) {
        this.client = client;
        this.socket = socket;
        this.sendQueue = sendQueue;
    }

    // 쓰다가 끊기거나 close()가 interrupt로 깨우면 끝나고, 끝나면 연결을 닫는다.
    @Override
    public void run() {
        try {
            writeClientMessages();
        } catch (IOException e) {
            if (!socket.isClosed()) {
                log.warn("연결 끊김", e);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            client.close();
        }
    }

    private void writeClientMessages() throws IOException, InterruptedException {
        BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream());

        while (true) {
            // take(): 큐가 비어 있을 때 들어올 때까지 스레드가 멈춰서 가디려줍니다.
            ClientMsg clientMsg = sendQueue.take(); // InterruptedException
            String encodedOutputMessage = encode(clientMsg);

            out.write(encodedOutputMessage.getBytes(UTF_8)); // IOException
            out.write('\n');
            out.flush();

            log.atLevel(MessageLog.logLevelFor(clientMsg)).log("송신 {}", encodedOutputMessage);
        }
    }
}
