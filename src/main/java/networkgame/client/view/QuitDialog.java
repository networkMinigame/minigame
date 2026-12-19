package networkgame.client.view;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import javax.swing.*;
import networkgame.client.assets.QuitDialogAssets;

/** 나무 판자 모양의 종료 확인 대화상자. 기본 선택은 취소라서 Enter·Esc는 취소로 처리한다. */
public final class QuitDialog {

    // 출처: 피그마 종료 확인 대화상자 미리보기. 패널 그림(452×276)의 왼쪽 위 기준 버튼 칸 위치다.
    private static final int QUIT_BUTTON_X = 48;
    private static final int CANCEL_BUTTON_X = 232;
    private static final int BUTTON_Y = 179;
    private static final String CANCEL_ACTION = "cancel";

    private final JDialog dialog;
    private boolean quitChosen;

    /** 대화상자를 띄우고 닫힐 때까지 기다린 뒤, "종료"를 눌렀는지 돌려준다. EDT에서 부른다. */
    public static boolean confirm(JFrame frame, QuitDialogAssets quitDialogAssets, boolean muted, Runnable toggleMute) {
        QuitDialog quitDialog = new QuitDialog(frame, quitDialogAssets, muted, toggleMute);
        // 모달이라 창이 닫힐 때까지 돌아오지 않는다. 그동안에도 EDT는 다른 이벤트를 처리한다.
        quitDialog.dialog.setVisible(true);
        return quitDialog.quitChosen;
    }

    private QuitDialog(JFrame frame, QuitDialogAssets quitDialogAssets, boolean muted, Runnable toggleMute) {
        dialog = createBorderlessModal(frame);
        dialog.setContentPane(createPanel(quitDialogAssets.panel()));
        // this::chooseQuit은 버튼을 눌렀을 때 부를 메서드를 넘긴다(() -> chooseQuit()와 같다).
        // chooseQuit()처럼 괄호를 붙이면 대화상자를 만드는 지금 바로 실행돼 버린다.
        // 람다 본문을 여기 직접 쓰지 않는 건, 결과(quitChosen)를 바꾸는 곳을 chooseQuit·chooseCancel 두 메서드로 모으기 위해서다.
        // Esc·Enter(bindKeysToCancel)도 같은 chooseCancel을 부른다.
        addButton(ImageButtons.create(quitDialogAssets.quit(), this::chooseQuit), QUIT_BUTTON_X);
        addButton(ImageButtons.create(quitDialogAssets.cancel(), this::chooseCancel), CANCEL_BUTTON_X);
        JToggleButton mute = MuteButton.create(muted, toggleMute);
        mute.setBounds(146, 139, 160, 34);
        dialog.getContentPane().add(mute);
        bindKeysToCancel();
        dialog.pack();
        dialog.setLocationRelativeTo(frame);
    }

    // 패널 그림의 둥근 모서리 바깥이 비쳐 보이려면 창 배경이 투명해야 한다. 테두리 없는 창에서만 된다.
    private static JDialog createBorderlessModal(JFrame frame) {
        JDialog dialog = new JDialog(frame, true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setUndecorated(true);
        dialog.setBackground(new Color(0, 0, 0, 0));
        return dialog;
    }

    // 버튼을 그림 위 정해진 칸에 직접 놓으므로 레이아웃을 쓰지 않는다(null).
    private static JPanel createPanel(BufferedImage background) {
        JPanel panel = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics graphics) {
                graphics.drawImage(background, 0, 0, null);
            }
        };
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(background.getWidth(), background.getHeight()));
        return panel;
    }

    // 크기는 버튼 그림 크기 그대로다.
    private void addButton(JButton button, int x) {
        button.setSize(button.getPreferredSize());
        button.setLocation(x, BUTTON_Y);
        dialog.getContentPane().add(button);
    }

    private void chooseQuit() {
        quitChosen = true;
        dialog.dispose();
    }

    private void chooseCancel() {
        dialog.dispose();
    }

    // 버튼이 포커스를 받지 않으므로 키는 대화상자 단위로 묶는다.
    private void bindKeysToCancel() {
        JRootPane rootPane = dialog.getRootPane();
        InputMap keys = rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        keys.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), CANCEL_ACTION);
        keys.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), CANCEL_ACTION);
        rootPane.getActionMap().put(CANCEL_ACTION, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                chooseCancel();
            }
        });
    }
}
