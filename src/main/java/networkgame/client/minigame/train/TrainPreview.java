package networkgame.client.minigame.train;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import javax.swing.*;
import networkgame.client.minigame.train.view.QuitDialog;
import networkgame.client.minigame.train.view.TrainView;
import networkgame.client.minigame.train.view.assets.QuitDialogAssets;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 서버 없이 열차 승객 세기 첫 화면만 띄워 보는 실행 진입점. */
public final class TrainPreview {

    private static final Logger log = LoggerFactory.getLogger(TrainPreview.class);
    private static final String REQUEST_QUIT_ACTION = "requestQuit";

    private TrainPreview() {}

    public static void main(String[] args) {
        // 파일 읽기는 EDT를 막지 않게 main 스레드에서 끝내고, 화면만 EDT로 넘긴다.
        TrainAssets trainAssets;
        QuitDialogAssets quitDialogAssets;
        try {
            trainAssets = TrainAssets.load();
            quitDialogAssets = QuitDialogAssets.load();
        } catch (IOException exception) {
            log.error("열차 에셋 읽기 실패", exception);
            return;
        }

        SwingUtilities.invokeLater(() -> showFullScreenWindow(trainAssets, quitDialogAssets));
    }

    private static void showFullScreenWindow(TrainAssets trainAssets, QuitDialogAssets quitDialogAssets) {
        FlatLightLaf.setup();
        JFrame window = new JFrame("열차 승객 세기");
        Runnable onQuitRequested = () -> quitIfConfirmed(window, quitDialogAssets);
        // 테두리 없애기는 창이 화면에 붙기(setVisible) 전에만 할 수 있다.
        window.setUndecorated(true);
        window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                onQuitRequested.run();
            }
        });
        window.setContentPane(new TrainView(trainAssets, quitDialogAssets.quit(), onQuitRequested));
        coverScreen(window);
        bindEscape(window, onQuitRequested);
        window.setVisible(true);
    }

    private static void quitIfConfirmed(JFrame window, QuitDialogAssets quitDialogAssets) {
        if (playerChoseQuit(window, quitDialogAssets)) {
            window.dispose();
        }
    }

    // 종료 확인 대화상자를 띄우고, 닫힐 때까지 기다렸다가 "종료"를 골랐는지 돌려준다.
    private static boolean playerChoseQuit(JFrame window, QuitDialogAssets quitDialogAssets) {
        return QuitDialog.confirm(window, quitDialogAssets);
    }

    // 전용 전체화면(setFullScreenWindow)은 알트탭과 대화상자가 불안정해서, 테두리 없는 창을 기본 모니터 크기로 맞춘다.
    private static void coverScreen(JFrame window) {
        Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration()
                .getBounds();
        window.setBounds(screenBounds);
    }

    // 포커스가 창 안 어느 컴포넌트에 있어도 Esc를 받도록 창 단위로 묶는다.
    private static void bindEscape(JFrame window, Runnable onQuitRequested) {
        JRootPane rootPane = window.getRootPane();
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), REQUEST_QUIT_ACTION);
        rootPane.getActionMap().put(REQUEST_QUIT_ACTION, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                onQuitRequested.run();
            }
        });
    }
}
