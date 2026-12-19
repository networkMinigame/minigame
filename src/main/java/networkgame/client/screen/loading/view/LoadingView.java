package networkgame.client.screen.loading.view;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.JPanel;
import networkgame.client.view.StaticBackground;

/** 게시판 배경과 하단의 로딩 진행 바를 그린다. */
public final class LoadingView extends JPanel {
    private final StaticBackground background = new StaticBackground();
    private static final Color BAR_BORDER = new Color(138, 156, 122);
    private static final Color BAR_TRACK = new Color(17, 45, 40);
    private static final Color BAR_FILL = new Color(255, 224, 102);
    private final BufferedImage loadingBackground;
    private final int loadingBackgroundWidth;
    private final int loadingBackgroundHeight;
    private double progress;

    public LoadingView(BufferedImage loadingBackground) {
        this.loadingBackground = Objects.requireNonNull(loadingBackground);
        this.loadingBackgroundWidth = loadingBackground.getWidth();
        this.loadingBackgroundHeight = loadingBackground.getHeight();
        setBackground(Color.BLACK);
    }

    public void setProgress(double progress) {
        if (this.progress == progress) {
            return;
        }
        this.progress = progress;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (!hasPaintableSize()) {
            return;
        }
        LoadingBackgroundLayout layout = LoadingBackgroundLayout.fitToWindow(
                getWidth(), getHeight(), loadingBackgroundWidth, loadingBackgroundHeight);
        int x = layout.x();
        int y = layout.y();
        int width = layout.width();
        int height = layout.height();
        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            background.paint(
                    canvas,
                    getWidth(),
                    getHeight(),
                    base -> base.drawImage(loadingBackground, x, y, width, height, null));
            drawProgressBar(canvas, layout);
        } finally {
            canvas.dispose();
        }
    }

    private boolean hasPaintableSize() {
        return getWidth() > 0 && getHeight() > 0;
    }

    private void drawProgressBar(Graphics2D canvas, LoadingBackgroundLayout background) {
        LoadingBarLayout bar = LoadingBarLayout.fitToBackground(background, progress);
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        fillRoundedBar(canvas, bar.border(), BAR_BORDER);
        fillRoundedBar(canvas, bar.track(), BAR_TRACK);
        fillRoundedBar(canvas, bar.fill(), BAR_FILL);
    }

    private void fillRoundedBar(Graphics2D canvas, LoadingBarLayout.Bounds bounds, Color color) {
        double diameter = bounds.height();
        canvas.setColor(color);
        canvas.fill(new RoundRectangle2D.Double(
                bounds.x(), bounds.y(), bounds.width(), bounds.height(), diameter, diameter));
    }
}
