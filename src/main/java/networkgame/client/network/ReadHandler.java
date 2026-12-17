package networkgame.client.network;

import static networkgame.protocol.MessageCodec.decodeServer;

import java.io.IOException;
import java.net.Socket;
import java.util.function.Consumer;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import networkgame.util.MessageLog;
import networkgame.util.Utf8LineReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;

class ReadHandler implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(ReadHandler.class);

    private final Client client;
    private final Socket socket;
    // 외부로부터 작업을 전달받아 단순히 값을 받고 읽습니다.
    private final Consumer<ServerMsg> onMessage;

    ReadHandler(Client client, Socket socket, Consumer<ServerMsg> onMessage) {
        this.client = client;
        this.socket = socket;
        this.onMessage = onMessage;
    }

    // 읽다가 끊기든 서버가 닫든 끝나면 연결을 닫는다.
    @Override
    public void run() {
        try {
            readServerMessages();
        } catch (IOException e) {
            if (!socket.isClosed()) {
                log.warn("연결 끊김", e);
            }
        } finally {
            client.close();
        }
    }

    /** PING은 Reader에서 전송 큐로 응답하고, 다른 메시지는 화면 쪽 콜백으로 전달한다. */
    private void readServerMessages() throws IOException {
        Utf8LineReader in = new Utf8LineReader(socket.getInputStream());

        String inputMessage;
        while ((inputMessage = in.readLine()) != null) { // IOException
            if (inputMessage.isBlank()) {
                continue;
            }

            try {
                ServerMsg serverMsg = decodeServer(inputMessage);
                log.atLevel(MessageLog.logLevelFor(serverMsg)).log("수신 {}", inputMessage);
                if (serverMsg instanceof ServerMsg.Ping(long t)) {
                    client.send(new ClientMsg.Pong(t));
                } else {
                    onMessage.accept(serverMsg);
                }
            } catch (JacksonException e) { // RuntimeException
                log.warn("잘못된 서버 메시지", e); // 이 줄만 버리고 계속 읽음
            }
        }

        log.debug("서버가 연결을 닫음");
    }
}
