package networkgame.client.view;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;

/** 테두리 없는 창을 기본 모니터 크기로 맞추고, 제목 표시줄 대신 Esc로 종료를 요청받는다. EDT에서 부른다. */
public final class FullScreenWindow {

    private static final String REQUEST_QUIT_ACTION = "requestQuit";

    private FullScreenWindow() {}

    // 전용 전체화면(setFullScreenWindow)은 알트탭과 대화상자가 불안정해서, 테두리 없는 창을 기본 모니터 크기로 맞춘다.
    // 테두리 없애기는 창이 화면에 붙기(setVisible) 전에만 할 수 있다.
    public static void coverScreen(JFrame window) {
        window.setUndecorated(true);
        Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration()
                .getBounds();
        window.setBounds(screenBounds);
    }

    // 포커스가 창 안 어느 컴포넌트에 있어도 Esc를 받도록 창 단위로 묶는다.
    public static void bindEscape(JFrame window, Runnable onQuitRequested) {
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
