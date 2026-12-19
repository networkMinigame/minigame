package networkgame.client.view;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.JPanel;

/** 패널의 여백과 고정 그림을 합쳐 화면마다 최근 배경 한 장만 보관한다. */
public final class StaticBackground {
    private BackgroundKey cachedKey;
    private BufferedImage image;

    public void paint(Graphics2D target, JPanel panel, Consumer<Graphics2D> drawContent) {
        AffineTransform transform = target.getTransform();
        if (!canCache(transform)) {
            paintDirectly(target, panel, drawContent);
            return;
        }
        BackgroundKey key = BackgroundKey.from(panel, transform);
        if (!key.equals(cachedKey)) {
            image = render(target, key, drawContent);
            cachedKey = key;
        }
        target.drawImage(image, key.pixelsToPanel(), null);
    }

    private static boolean canCache(AffineTransform transform) {
        return transform.getScaleX() > 0
                && transform.getScaleY() > 0
                && transform.getShearX() == 0
                && transform.getShearY() == 0;
    }

    private static void paintDirectly(Graphics2D target, JPanel panel, Consumer<Graphics2D> drawContent) {
        Graphics2D canvas = (Graphics2D) target.create();
        try {
            canvas.setColor(panel.getBackground());
            canvas.fillRect(0, 0, panel.getWidth(), panel.getHeight());
            drawContent.accept(canvas);
        } finally {
            canvas.dispose();
        }
    }

    private static BufferedImage render(Graphics2D target, BackgroundKey key, Consumer<Graphics2D> drawContent) {
        BufferedImage result = new BufferedImage(key.pixelWidth(), key.pixelHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = result.createGraphics();
        try {
            canvas.setColor(key.color());
            canvas.fillRect(0, 0, result.getWidth(), result.getHeight());
            canvas.setRenderingHints(target.getRenderingHints());
            canvas.scale(key.scaleX(), key.scaleY());
            drawContent.accept(canvas);
        } finally {
            canvas.dispose();
        }
        return result;
    }

    private record BackgroundKey(int width, int height, Color color, double scaleX, double scaleY) {
        static BackgroundKey from(JPanel panel, AffineTransform transform) {
            return new BackgroundKey(
                    panel.getWidth(),
                    panel.getHeight(),
                    panel.getBackground(),
                    transform.getScaleX(),
                    transform.getScaleY());
        }

        int pixelWidth() {
            return (int) Math.ceil(width * scaleX);
        }

        int pixelHeight() {
            return (int) Math.ceil(height * scaleY);
        }

        AffineTransform pixelsToPanel() {
            // 배경에 이미 적용한 모니터 배율을 Swing이 다시 곱하지 않도록 상쇄한다.
            return AffineTransform.getScaleInstance(1 / scaleX, 1 / scaleY);
        }
    }
}
