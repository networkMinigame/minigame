package networkgame.client.minigame.train;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import javax.swing.*;
import networkgame.client.minigame.train.view.TrainView;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 서버 없이 열차 승객 세기 첫 화면만 띄워 보는 실행 진입점. */
public final class TrainPreview {

    private static final Logger log = LoggerFactory.getLogger(TrainPreview.class);
    private static final String CONFIRM_QUIT_ACTION = "confirmQuit";
    private static final String QUIT = "종료";
    private static final String CANCEL = "취소";
    // showOptionDialog는 누른 버튼의 배열 위치를 돌려준다. 창을 그냥 닫으면 -1이다.
    private static final int QUIT_OPTION = 0;

    private TrainPreview() {}

    public static void main(String[] args) {
        // 파일 읽기는 EDT를 막지 않게 main 스레드에서 끝내고, 화면만 EDT로 넘긴다.
        TrainAssets trainAssets;
        try {
            trainAssets = TrainAssets.load();
        } catch (IOException exception) {
            log.error("열차 에셋 읽기 실패", exception);
            return;
        }

        SwingUtilities.invokeLater(() -> showFullScreenWindow(trainAssets));
    }

    private static void showFullScreenWindow(TrainAssets trainAssets) {
        FlatLightLaf.setup();
        JFrame window = new JFrame("열차 승객 세기");
        // 테두리 없애기는 창이 화면에 붙기(setVisible) 전에만 할 수 있다.
        window.setUndecorated(true);
        window.setContentPane(new TrainView(trainAssets));
        coverScreen(window);
        bindEscapeToQuit(window);
        window.setVisible(true);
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
    private static void bindEscapeToQuit(JFrame window) {
        JRootPane rootPane = window.getRootPane();
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), CONFIRM_QUIT_ACTION);
        rootPane.getActionMap().put(CONFIRM_QUIT_ACTION, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                quitIfConfirmed(window);
            }
        });
    }

    // 기본 선택을 "취소"로 둬서 Enter나 Esc를 한 번 더 눌러도 바로 꺼지지 않는다.
    private static void quitIfConfirmed(JFrame window) {
        String[] options = {QUIT, CANCEL};
        int chosenOption = JOptionPane.showOptionDialog(
                window,
                "게임을 종료할까요?",
                QUIT,
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                CANCEL);
        if (chosenOption == QUIT_OPTION) {
            window.dispose();
        }
    }
}
