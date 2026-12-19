package networkgame.client.view;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/** 화면마다 마지막 크기의 배경 하나만 보관한다. */
public final class StaticBackground {
    private BufferedImage image;
    private int width;
    private int height;
    private double scaleX;
    private double scaleY;

    public void paint(Graphics2D target, int width, int height, Consumer<Graphics2D> render) {
        AffineTransform transform = target.getTransform();
        double sx = transform.getScaleX();
        double sy = transform.getScaleY();
        if (sx <= 0 || sy <= 0 || transform.getShearX() != 0 || transform.getShearY() != 0) {
            render.accept(target);
            return;
        }
        if (image == null || this.width != width || this.height != height || scaleX != sx || scaleY != sy) {
            // 모니터 배율까지 반영한 픽셀 크기로 그려서 확대할 때 격자가 흐려지지 않게 한다.
            BufferedImage next = new BufferedImage(
                    (int) Math.ceil(width * sx), (int) Math.ceil(height * sy), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D canvas = next.createGraphics();
            try {
                canvas.setRenderingHints(target.getRenderingHints());
                canvas.scale(sx, sy);
                render.accept(canvas);
            } finally {
                canvas.dispose();
            }
            image = next;
            this.width = width;
            this.height = height;
            scaleX = sx;
            scaleY = sy;
        }
        target.drawImage(image, AffineTransform.getScaleInstance(1 / sx, 1 / sy), null);
    }
}
