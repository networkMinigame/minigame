package networkgame.client.loading.view;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;

public final class LoadingView extends JPanel {
    private final BufferedImage background;

    public LoadingView(BufferedImage background) {
        this.background = background;
        setBackground(Color.BLACK);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        double scale =
                Math.min((double) getWidth() / background.getWidth(), (double) getHeight() / background.getHeight());
        int width = (int) (background.getWidth() * scale);
        int height = (int) (background.getHeight() * scale);
        graphics.drawImage(background, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
    }
}
