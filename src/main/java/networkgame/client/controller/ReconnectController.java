package networkgame.client.controller;

import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import networkgame.client.network.Client;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 재접속은 작업 스레드에서 수행하고 결과와 화면 처리는 EDT에서 전달한다. */
public final class ReconnectController {
    private static final Logger log = LoggerFactory.getLogger(ReconnectController.class);
    private final JFrame clientFrame;
    private final Client client;
    private final Function<Client, Boolean> startClient;

    public ReconnectController(JFrame clientFrame, Client client, Function<Client, Boolean> startClient) {
        this.clientFrame = clientFrame;
        this.client = client;
        this.startClient = startClient;
    }

    public void showReconnectOptions(String message) {
        Object[] options = {"확인", "재연결 시도"};
        int selected = JOptionPane.showOptionDialog(
                clientFrame,
                message,
                "서버 연결",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[0]);
        if (selected == 1 && clientFrame.isDisplayable()) {
            reconnect();
        } else {
            clientFrame.dispose();
        }
    }

    void reconnect() {
        log.info("서버 재접속 시도");
        new SwingWorker<Client, Void>() {
            @Override
            protected Client doInBackground() throws Exception {
                return client.reconnect();
            }

            @Override
            protected void done() {
                try {
                    startReconnectedClient(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    log.warn("재연결 중단", error);
                    showRetryIfWindowOpen();
                } catch (ExecutionException error) {
                    log.warn("재연결 실패", error.getCause());
                    showRetryIfWindowOpen();
                }
            }
        }.execute();
    }

    private void startReconnectedClient(Client reconnected) {
        if (!clientFrame.isDisplayable()) {
            log.debug("재접속 중 창이 닫혀 새 연결 정리");
            reconnected.close();
            return;
        }
        if (!startClient.apply(reconnected)) {
            if (clientFrame.isDisplayable()) showReconnectOptions("화면을 시작하지 못했습니다.");
            return;
        }
        log.info("재접속한 클라이언트 시작 완료");
        clientFrame.dispose();
    }

    private void showRetryIfWindowOpen() {
        if (clientFrame.isDisplayable()) {
            showReconnectOptions("연결 실패");
        }
    }
}
