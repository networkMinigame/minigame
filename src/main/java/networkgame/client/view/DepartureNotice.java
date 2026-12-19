package networkgame.client.view;

import java.awt.Color;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.Timer;

/** 경기 입력을 막지 않고 퇴장을 알린다. 결과 화면으로 곧바로 넘어가도 남은 시간 동안 보인다. */
public final class DepartureNotice {
    private final JLabel noticeLabel = new JLabel("참가자가 나갔습니다.");
    private final Timer hideTimer = new Timer(3_000, event -> dismiss());

    public DepartureNotice() {
        hideTimer.setRepeats(false);
        noticeLabel.setOpaque(true);
        noticeLabel.setForeground(Color.WHITE);
        noticeLabel.setBackground(new Color(34, 47, 57));
        noticeLabel.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        noticeLabel.setFont(noticeLabel.getFont().deriveFont(17f));
    }

    public void showOn(JLayeredPane layers) {
        Dimension size = noticeLabel.getPreferredSize();
        noticeLabel.setBounds(16, 16, size.width, size.height);
        if (noticeLabel.getParent() == null) layers.add(noticeLabel, JLayeredPane.PALETTE_LAYER);
        hideTimer.restart();
    }

    public void dismiss() {
        hideTimer.stop();
        var parent = noticeLabel.getParent();
        if (parent == null) return;
        parent.remove(noticeLabel);
        parent.repaint();
    }
}
