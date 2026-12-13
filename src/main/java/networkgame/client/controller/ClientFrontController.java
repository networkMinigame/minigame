package networkgame.client.controller;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Set;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import networkgame.client.input.ArrowKeys;
import networkgame.client.network.Client;
import networkgame.protocol.Direction;
import networkgame.protocol.RejectReason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 창·키 입력·연결 종료를 맡는다. ScreenRouter가 EDT에서 호출한다. */
public final class ClientFrontController implements ScreenWindow {
    private static final Logger log = LoggerFactory.getLogger(ClientFrontController.class);
    private final JFrame window;
    private final Client client;
    private final Runnable onDisconnected;
    private ArrowKeys keys;
    private boolean closing;

    public ClientFrontController(JFrame window, Client client, Runnable onDisconnected) {
        this.window = window;
        this.client = client;
        this.onDisconnected = onDisconnected;
    }

    @Override
    public void open(ScreenController firstScreen, Runnable onClosed) {
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        showScreen(firstScreen);
        window.setMinimumSize(new Dimension(620, 380));
        window.pack();
        window.setLocationRelativeTo(null);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                closing = true;
                onClosed.run();
                log.info("클라이언트 창 종료");
                client.close();
            }
        });
        keys = new ArrowKeys(window);
        window.setVisible(true);
    }

    @Override
    public void showScreen(ScreenController screen) {
        window.setContentPane(screen.view());
        window.setTitle(screen.windowTitle());
        window.revalidate();
        window.repaint();
    }

    @Override
    public void updateTitle(String title) {
        window.setTitle(title);
    }

    @Override
    public Set<Direction> pressedKeys() {
        return keys.pressed();
    }

    @Override
    public boolean isClosing() {
        return closing || !window.isDisplayable();
    }

    @Override
    public void closeOnReject(RejectReason reason) {
        log.info("입장 거절 reason={}", reason);
        closing = true;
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

    @Override
    public void closeOnConnectionLost() {
        closing = true;
        log.warn("서버 연결 끊김 안내");
        onDisconnected.run();
    }
}
