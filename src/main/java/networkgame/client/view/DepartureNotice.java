package networkgame.client.view;

import java.awt.Color;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.Timer;

/** 경기 입력을 막지 않고 퇴장을 알린다. 결과 화면으로 곧바로 넘어가도 남은 시간 동안 보인다. */
public final class DepartureNotice {
    private final JLabel label = new JLabel("참가자가 나갔습니다.");
    private final Timer timer = new Timer(3_000, event -> dismiss());

    public DepartureNotice() {
        timer.setRepeats(false);
        label.setOpaque(true);
        label.setForeground(Color.WHITE);
        label.setBackground(new Color(34, 47, 57));
        label.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        label.setFont(label.getFont().deriveFont(17f));
    }

    public void showOn(JLayeredPane layers) {
        Dimension size = label.getPreferredSize();
        label.setBounds(16, 16, size.width, size.height);
        if (label.getParent() == null) layers.add(label, JLayeredPane.PALETTE_LAYER);
        timer.restart();
    }

    public void dismiss() {
        timer.stop();
        var parent = label.getParent();
        if (parent == null) return;
        parent.remove(label);
        parent.repaint();
    }
}
