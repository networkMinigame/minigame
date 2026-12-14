package networkgame.client.loading.view;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.JPanel;

/** 경기 시작 전까지 로딩 배경을 그린다. */
public final class LoadingView extends JPanel {
    private final BufferedImage loadingBackground;
    private final int loadingBackgroundWidth;
    private final int loadingBackgroundHeight;

    public LoadingView(BufferedImage loadingBackground) {
        this.loadingBackground = Objects.requireNonNull(loadingBackground);
        this.loadingBackgroundWidth = loadingBackground.getWidth();
        this.loadingBackgroundHeight = loadingBackground.getHeight();
        setBackground(Color.BLACK);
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
            canvas.drawImage(loadingBackground, x, y, width, height, null);
        } finally {
            canvas.dispose();
        }
    }

    private boolean hasPaintableSize() {
        return getWidth() > 0 && getHeight() > 0;
    }
}
