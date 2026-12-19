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
    private final Consumer<ServerMsg> serverMessageHandler;

    ReadHandler(Client client, Socket socket, Consumer<ServerMsg> serverMessageHandler) {
        this.client = client;
        this.socket = socket;
        this.serverMessageHandler = serverMessageHandler;
    }

    @Override
    public void run() {
        Client.CloseReason reason = Client.CloseReason.MESSAGE_HANDLER_ERROR;
        IOException failure = null;
        try {
            readServerMessages();
            reason = Client.CloseReason.EOF;
        } catch (IOException error) {
            reason = Client.CloseReason.READ_ERROR;
            failure = error;
        } finally {
            client.close(reason, failure);
        }
    }

    /** PING은 Reader에서 전송 큐로 응답하고, 다른 메시지는 화면 쪽 콜백으로 전달한다. */
    private void readServerMessages() throws IOException {
        Utf8LineReader in = new Utf8LineReader(socket.getInputStream());

        String inputMessage;
        while ((inputMessage = in.readLine()) != null) {
            if (inputMessage.isBlank()) continue;

            ServerMsg serverMsg;
            try {
                serverMsg = decodeServer(inputMessage);
            } catch (JacksonException error) {
                log.warn("서버 메시지 1건 건너뜀 cause={}", error.getClass().getSimpleName());
                log.debug("서버 메시지 해석 실패", error);
                continue;
            }
            log.atLevel(MessageLog.logLevelFor(serverMsg)).log("수신 {}", inputMessage);
            if (serverMsg instanceof ServerMsg.Ping(long t)) {
                client.send(new ClientMsg.Pong(t));
            } else {
                serverMessageHandler.accept(serverMsg);
            }
        }
    }
}
