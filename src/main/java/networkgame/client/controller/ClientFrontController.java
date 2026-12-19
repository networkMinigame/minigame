package networkgame.client.controller;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.input.ArrowKeys;
import networkgame.client.network.Client;
import networkgame.client.view.DepartureNotice;
import networkgame.client.view.FullScreenWindow;
import networkgame.client.view.MuteButton;
import networkgame.client.view.QuitDialog;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.RejectReason;
import networkgame.protocol.ServerMsg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 창과 현재 화면의 수명주기를 관리한다. 생성자와 화면 관련 메서드는 EDT에서 호출한다. */
public final class ClientFrontController {
    private static final Logger log = LoggerFactory.getLogger(ClientFrontController.class);
    private static final int FRAME_MILLIS = 16;
    private static final int INPUT_SEND_MILLIS = 33;
    private final JFrame clientFrame;
    private final Client client;
    private final ClientMsg.Join joinRequest;
    private final Runnable onDisconnected;
    private final ScreenRouter screenRouter;
    private final QuitDialogAssets quitDialogAssets;
    private final DepartureNotice departureNotice = new DepartureNotice();
    private boolean closing;
    private Timer[] screenTimers;

    public ClientFrontController(
            JFrame clientFrame,
            Client client,
            ClientMsg.Join joinRequest,
            ScreenRouter screenRouter,
            QuitDialogAssets quitDialogAssets,
            Runnable onDisconnected) {
        this.clientFrame = clientFrame;
        this.client = client;
        this.joinRequest = joinRequest;
        this.screenRouter = screenRouter;
        this.quitDialogAssets = quitDialogAssets;
        this.onDisconnected = onDisconnected;
    }

    public void start() {
        configureWindow();
        ArrowKeys arrowKeys = new ArrowKeys(clientFrame);
        screenRouter.setScreenChangeListener(screenController -> onScreenChanged(screenController, arrowKeys));
        screenTimers = createTimers(arrowKeys);
        clientFrame.setVisible(true);
        for (Timer timer : screenTimers) {
            timer.start();
        }
        startReceivingAndSendJoin();
    }

    private void configureWindow() {
        clientFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        applyScreenToWindow(screenRouter.currentScreen());
        FullScreenWindow.coverScreen(clientFrame);
        // 제목 표시줄이 없어서 Esc로 닫는다. dispose하면 아래 windowClosed 정리 경로를 그대로 탄다.
        FullScreenWindow.bindEscape(clientFrame, this::quitIfConfirmed);
        MuteButton.bindShortcut(clientFrame.getRootPane(), screenRouter::toggleMute);
        clientFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                closing = true;
                stopScreenUpdates();
                log.info("클라이언트 창 종료");
                client.close();
            }
        });
    }

    private void quitIfConfirmed() {
        if (closing) {
            return;
        }
        if (confirmQuitWhileOpen()) {
            clientFrame.dispose();
        }
    }

    // 모달 대화상자가 떠 있는 동안 연결이 끊기거나 입장이 거절돼 창이 먼저 닫혔을 수 있다.
    private boolean confirmQuitWhileOpen() {
        return QuitDialog.confirm(clientFrame, quitDialogAssets, screenRouter.isMuted(), screenRouter::toggleMute)
                && clientFrame.isDisplayable();
    }

    private void onScreenChanged(ScreenController screenController, ArrowKeys arrowKeys) {
        // 마지막 로딩 프레임과 START 사이에 누른 키도 다음 화면으로 넘기지 않는다.
        arrowKeys.takePresses();
        if (!screenRouter.isShowingGameOrResult()) departureNotice.dismiss();
        applyScreenToWindow(screenController);
    }

    private Timer[] createTimers(ArrowKeys arrowKeys) {
        return new Timer[] {
            new Timer(FRAME_MILLIS, event -> screenRouter.updateFrame(arrowKeys.pressed(), arrowKeys.takePresses())),
            new Timer(INPUT_SEND_MILLIS, event -> screenRouter.sendPendingInput(arrowKeys.pressed()))
        };
    }

    private void startReceivingAndSendJoin() {
        client.start(
                serverMsg -> SwingUtilities.invokeLater(() -> handleServerMessageIfOpen(serverMsg)),
                () -> SwingUtilities.invokeLater(this::handleConnectionLost));
        client.send(joinRequest);
    }

    private void handleServerMessageIfOpen(ServerMsg serverMsg) {
        if (closing) {
            return;
        }
        if (serverMsg instanceof ServerMsg.Reject reject) {
            showRejectionAndClose(reject.reason());
            return;
        }
        if (serverMsg instanceof ServerMsg.Left && screenRouter.isShowingGameOrResult()) {
            departureNotice.showOn(clientFrame.getLayeredPane());
        }
        screenRouter.routeServerMessage(serverMsg);
        clientFrame.setTitle(screenRouter.currentScreen().windowTitle());
    }

    private void applyScreenToWindow(ScreenController screenController) {
        clientFrame.setContentPane(screenController.view());
        clientFrame.setTitle(screenController.windowTitle());
        clientFrame.revalidate();
        clientFrame.repaint();
    }

    private void showRejectionAndClose(RejectReason reason) {
        log.info("입장 거절 reason={}", reason);
        closing = true;
        stopScreenUpdates();
        JOptionPane.showMessageDialog(clientFrame, rejectMessage(reason), "입장 거절", JOptionPane.WARNING_MESSAGE);
        clientFrame.dispose();
    }

    private static String rejectMessage(RejectReason reason) {
        return switch (reason) {
            case FULL -> "로비 정원이 가득 찼습니다.";
            case GAME_STARTED -> "이미 게임이 시작되어 입장할 수 없습니다.";
            case NAME_TAKEN -> "이미 사용 중인 이름입니다. 이름을 변경한 뒤 다시 접속해 주세요.";
        };
    }

    private void handleConnectionLost() {
        if (shouldSkipDisconnectDialog()) {
            return;
        }
        closing = true;
        stopScreenUpdates();
        log.warn("서버 연결 끊김 안내");
        onDisconnected.run();
    }

    private boolean shouldSkipDisconnectDialog() {
        return closing || !clientFrame.isDisplayable();
    }

    private void stopScreenUpdates() {
        departureNotice.dismiss();
        screenRouter.deactivateCurrentScreen();
        if (screenTimers != null) {
            for (Timer timer : screenTimers) {
                timer.stop();
            }
        }
    }
}
