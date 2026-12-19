package networkgame.client.screen.train.view;

import java.awt.*;
import java.awt.image.BufferedImage;

final class TrainCounterRenderer {
    // 카운터는 카메라를 따라가지 않고 내 칸 오른쪽 위에 고정한다. 칸 픽셀 기준이다.
    private static final int COUNTER_CENTER_X = TrainCamera.VIEW_WIDTH - 110;
    private static final int COUNTER_TOP = 54;
    private static final int COUNTER_HEIGHT = 172;
    private static final int COUNTER_ARROW_SCALE = 2;
    private static final float COUNTER_FONT_SIZE = 84f;
    // 화살표는 그림이라 획을 둘 수 없어, 한 색으로 칠한 복사본을 이만큼씩 여덟 방향으로 밀어 그려 외곽선을 만든다.
    private static final int COUNTER_ARROW_OUTLINE = 3;

    private final BufferedImage upArrow;
    private final BufferedImage downArrow;
    private final BufferedImage counterUpOutline;
    private final BufferedImage counterDownOutline;

    TrainCounterRenderer(BufferedImage upArrow, BufferedImage downArrow) {
        this.upArrow = upArrow;
        this.downArrow = downArrow;
        counterUpOutline = solidColorCopy(upArrow, TrainNumberRenderer.OUTLINE);
        counterDownOutline = solidColorCopy(downArrow, TrainNumberRenderer.OUTLINE);
    }

    // 숫자 위아래 화살표는 위 키로 올리고 아래 키로 내린다는 안내다.
    void draw(Graphics2D cell, Font font, int count) {
        int downArrowTop = COUNTER_TOP + COUNTER_HEIGHT - arrowHeight(downArrow);
        drawCounterArrow(cell, upArrow, counterUpOutline, COUNTER_TOP);
        drawCounterArrow(cell, downArrow, counterDownOutline, downArrowTop);
        Point center = new Point(COUNTER_CENTER_X, COUNTER_TOP + COUNTER_HEIGHT / 2);
        TrainNumberRenderer.drawCentered(cell, font.deriveFont(Font.BOLD, COUNTER_FONT_SIZE), count, center);
    }

    private static void drawCounterArrow(Graphics2D cell, BufferedImage arrow, BufferedImage outline, int top) {
        Rectangle arrowBounds = counterArrowBounds(arrow, top);
        drawArrowOutline(cell, outline, arrowBounds);
        drawImageIn(cell, arrow, arrowBounds);
    }

    private static Rectangle counterArrowBounds(BufferedImage arrow, int top) {
        int width = arrow.getWidth() * COUNTER_ARROW_SCALE;
        int left = COUNTER_CENTER_X - width / 2;
        return new Rectangle(left, top, width, arrowHeight(arrow));
    }

    private static void drawArrowOutline(Graphics2D cell, BufferedImage outline, Rectangle arrowBounds) {
        for (int offsetX = -1; offsetX <= 1; offsetX++) {
            for (int offsetY = -1; offsetY <= 1; offsetY++) {
                Rectangle shiftedBounds = new Rectangle(arrowBounds);
                shiftedBounds.translate(offsetX * COUNTER_ARROW_OUTLINE, offsetY * COUNTER_ARROW_OUTLINE);
                drawImageIn(cell, outline, shiftedBounds);
            }
        }
    }

    private static void drawImageIn(Graphics2D cell, BufferedImage image, Rectangle bounds) {
        cell.drawImage(image, bounds.x, bounds.y, bounds.width, bounds.height, null);
    }

    // 모양(투명도)은 그대로 두고 색만 바꾼 그림이다.
    private static BufferedImage solidColorCopy(BufferedImage image, Color color) {
        BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D canvas = copy.createGraphics();
        try {
            canvas.drawImage(image, 0, 0, null);
            canvas.setComposite(AlphaComposite.SrcIn);
            canvas.setColor(color);
            canvas.fillRect(0, 0, image.getWidth(), image.getHeight());
        } finally {
            canvas.dispose();
        }
        return copy;
    }

    private static int arrowHeight(BufferedImage arrow) {
        return arrow.getHeight() * COUNTER_ARROW_SCALE;
    }
}
