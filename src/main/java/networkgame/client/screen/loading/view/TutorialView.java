package networkgame.client.screen.loading.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import networkgame.protocol.LoadingTiming;

public final class TutorialView extends JPanel {
    private static final Color INK = new Color(45, 33, 25);
    private static final Color PAPER = new Color(248, 244, 237);
    private final JLabel countdownLabel = new JLabel("", SwingConstants.CENTER);

    public TutorialView(BufferedImage image) {
        super(new BorderLayout(0, 8));
        Objects.requireNonNull(image, "경기 튜토리얼 이미지가 필요합니다.");
        setBackground(PAPER);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        countdownLabel.setOpaque(true);
        countdownLabel.setBackground(INK);
        countdownLabel.setForeground(Color.WHITE);
        countdownLabel.setFont(countdownLabel.getFont().deriveFont(Font.BOLD, 26f));
        countdownLabel.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        add(countdownLabel, BorderLayout.NORTH);
        JPanel illustration = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                double scale =
                        Math.min((double) getWidth() / image.getWidth(), (double) getHeight() / image.getHeight());
                int width = (int) Math.round(image.getWidth() * scale);
                int height = (int) Math.round(image.getHeight() * scale);
                Graphics2D canvas = (Graphics2D) graphics.create();
                try {
                    canvas.setRenderingHint(
                            RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    canvas.drawImage(image, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
                } finally {
                    canvas.dispose();
                }
            }
        };
        illustration.setBackground(PAPER);
        add(illustration, BorderLayout.CENTER);
        showRemainingTime(LoadingTiming.TUTORIAL_DISPLAY_MILLIS);
    }

    public void showRemainingTime(long remainingMillis) {
        long seconds = Math.ceilDiv(remainingMillis, 1_000);
        String label = seconds == 0 ? "다른 참가자 준비 대기 중" : "경기 시작까지 " + seconds + "초";
        if (!label.equals(countdownLabel.getText())) countdownLabel.setText(label);
    }
}
