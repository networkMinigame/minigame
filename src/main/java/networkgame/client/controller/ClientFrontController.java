package networkgame.client.controller;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Set;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import networkgame.client.input.ArrowKeys;
import networkgame.client.network.Client;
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
    private final JFrame window;
    private final Client client;
    private final ClientMsg.Join join;
    private final Runnable onDisconnected;
    private final GameScreenTransition gameTransition;
    private ScreenController currentScreen;
    private boolean closing;
    private Timer[] timers;

    public ClientFrontController(
            JFrame window,
            Client client,
            ClientMsg.Join join,
            ScreenController initialScreen,
            Supplier<ScreenController> createGameScreen,
            Runnable onDisconnected) {
        this.window = window;
        this.client = client;
        this.join = join;
        this.currentScreen = initialScreen;
        this.onDisconnected = onDisconnected;
        gameTransition = new GameScreenTransition(initialScreen, createGameScreen, this::switchToScreen, client::send);
    }

    public void start() {
        configureWindow();
        configureInputAndTimers();
        window.setVisible(true);
        for (Timer timer : timers) {
            timer.start();
        }
        startMessageHandlersAndJoin();
    }

    private void configureWindow() {
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        switchToScreen(currentScreen);
        window.setMinimumSize(new Dimension(620, 380));
        window.pack();
        window.setLocationRelativeTo(null);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                closing = true;
                stopScreenUpdates();
                log.info("클라이언트 창 종료");
                client.close();
            }
        });
    }

    private void configureInputAndTimers() {
        ArrowKeys keys = new ArrowKeys(window);
        timers = new Timer[] {
            new Timer(
                    FRAME_MILLIS,
                    event -> currentScreen.updateFrame(gameTransition.isLoading() ? Set.of() : keys.pressed())),
            new Timer(INPUT_SEND_MILLIS, event -> {
                if (!gameTransition.isLoading()) currentScreen.sendPendingInput();
            })
        };
    }

    private void startMessageHandlersAndJoin() {
        client.start(
                serverMsg -> SwingUtilities.invokeLater(() -> handleServerMessageIfOpen(serverMsg)),
                () -> SwingUtilities.invokeLater(this::connectionLost));
        client.send(join);
    }

    private void handleServerMessageIfOpen(ServerMsg serverMsg) {
        if (closing) {
            return;
        }
        if (serverMsg instanceof ServerMsg.Reject reject) {
            closeOnReject(reject.reason());
            return;
        }
        boolean handledByTransition = gameTransition.handleTransitionMessage(serverMsg);
        if (!handledByTransition) {
            currentScreen.handle(serverMsg);
        }
        window.setTitle(currentScreen.windowTitle());
    }

    public void switchToScreen(ScreenController screen) {
        if (closing) {
            return;
        }
        if (currentScreen != null && !currentScreen.equals(screen)) {
            currentScreen.deactivate();
        }
        currentScreen = screen;
        applyCurrentScreenToWindow();
        log.info("화면 전환 controller={}", screen.getClass().getSimpleName());
    }

    private void applyCurrentScreenToWindow() {
        window.setContentPane(currentScreen.view());
        window.setTitle(currentScreen.windowTitle());
        window.revalidate();
        window.repaint();
    }

    private void closeOnReject(RejectReason reason) {
        log.info("입장 거절 reason={}", reason);
        closing = true;
        stopScreenUpdates();
        JOptionPane.showMessageDialog(window, rejectMessage(reason), "입장 거절", JOptionPane.WARNING_MESSAGE);
        window.dispose();
    }

    private static String rejectMessage(RejectReason reason) {
        return switch (reason) {
            case FULL -> "로비 정원이 가득 찼습니다.";
            case GAME_STARTED -> "이미 게임이 시작되어 입장할 수 없습니다.";
            case NAME_TAKEN -> "이미 사용 중인 이름입니다. 이름을 변경한 뒤 다시 접속해 주세요.";
        };
    }

    private void connectionLost() {
        if (shouldSkipDisconnectDialog()) {
            return;
        }
        closing = true;
        stopScreenUpdates();
        log.warn("서버 연결 끊김 안내");
        onDisconnected.run();
    }

    private boolean shouldSkipDisconnectDialog() {
        return closing || !window.isDisplayable();
    }

    private void stopScreenUpdates() {
        currentScreen.deactivate();
        if (timers != null) {
            for (Timer timer : timers) {
                timer.stop();
            }
        }
    }
}
