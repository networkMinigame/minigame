package networkgame.client.minigame.train;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.*;
import networkgame.client.minigame.train.view.TrainView;

/** 서버 없이 열차 승객 세기 첫 화면만 띄워 보는 실행 진입점 */
public final class TrainPreview {

    private static final String CONFIRM_QUIT = "confirmQuit";

    private TrainPreview() {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            JFrame jFrame = new JFrame("열차 승객 세기");
            jFrame.setUndecorated(true);
            jFrame.setContentPane(new TrainView());
            coverScreen(jFrame);
            bindEscapeToQuit(jFrame);
            jFrame.setVisible(true);
        });
    }

    // 전용 전체화면(setFullScreenWindow)은 알트탭, 대화상자가 불안정해,
    // 테두리 없는 창을 기본 모니터 크기로 맞춥니다.
    private static void coverScreen(JFrame jFrame) {
        Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration()
                .getBounds();
        jFrame.setBounds(bounds);
    }

    private static void bindEscapeToQuit(JFrame jFrame) {
        JRootPane jRootPane = jFrame.getRootPane();
        InputMap inputMap = jRootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), CONFIRM_QUIT);
        jRootPane.getActionMap().put(CONFIRM_QUIT, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                confirmQuit(jFrame);
            }
        });
    }

    private static void confirmQuit(JFrame jFrame) {
        Object[] options = {"종료", "취소"};
        int choice = JOptionPane.showOptionDialog(
                jFrame,
                "게임을 종료할까요?",
                "종료",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[1]);

        if (choice == 0) {
            jFrame.dispose();
        }
    }
}
