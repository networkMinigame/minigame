package networkgame.client.screen.result.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** 단상을 보면서 다음 경기 진행 여부를 고르는 영역. 화면 전환은 서버 응답을 기다린다. */
public final class ContinuePanel extends JPanel {
    private final JLabel question = new JLabel("참가자가 나갔습니다. 남은 인원으로 다음 경기를 할까요?", SwingConstants.CENTER);
    private final JLabel time = new JLabel();
    private final JButton play = new JButton("계속하기");
    private final JButton leave = new JButton("로비로 돌아가기");
    private long lastSeconds = -1;

    public ContinuePanel(Runnable onContinue, Runnable onReturn) {
        super(new BorderLayout(0, 8));
        setBackground(new Color(34, 47, 57));
        setBorder(BorderFactory.createEmptyBorder(14, 12, 12, 12));
        question.setForeground(Color.WHITE);
        question.setFont(question.getFont().deriveFont(Font.BOLD, 18f));
        add(question, BorderLayout.NORTH);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        actions.setOpaque(false);
        time.setForeground(new Color(239, 188, 87));
        time.setFont(time.getFont().deriveFont(Font.BOLD, 16f));
        actions.add(time);
        configureButton(leave, onReturn);
        configureButton(play, onContinue);
        play.setBackground(new Color(239, 188, 87));
        play.setForeground(new Color(22, 29, 34));
        actions.add(leave);
        actions.add(play);
        add(actions, BorderLayout.CENTER);
        JLabel hint = new JLabel("시간 안에 모두 동의해야 다음 경기가 시작됩니다.", SwingConstants.CENTER);
        hint.setForeground(new Color(188, 203, 211));
        add(hint, BorderLayout.SOUTH);
    }

    private static void configureButton(JButton button, Runnable action) {
        button.setFont(button.getFont().deriveFont(Font.BOLD, 16f));
        button.setMargin(new Insets(8, 20, 8, 20));
        button.addActionListener(event -> action.run());
    }

    public void showRemaining(long seconds) {
        if (seconds == lastSeconds) return;
        lastSeconds = seconds;
        time.setText(seconds + "초");
    }

    public void showWaiting(String message) {
        question.setText(message);
        leave.setEnabled(false);
        play.setEnabled(false);
    }
}
