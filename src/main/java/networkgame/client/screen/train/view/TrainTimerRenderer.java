package networkgame.client.screen.train.view;

import java.awt.*;

final class TrainTimerRenderer {
    private static final int TIMER_CENTER_Y = 90;
    private static final float TIMER_FONT_SIZE = 96f;
    private static final int TIMER_BADGE_RADIUS = 72;
    private static final Color TIMER_BADGE_FILL = new Color(0x3A, 0x1E, 0x0E, 200);

    private TrainTimerRenderer() {}

    static void draw(Graphics2D canvas, Font font, int centerX, int remainingSeconds) {
        drawTimerBadge(canvas, centerX);
        Point center = new Point(centerX, TIMER_CENTER_Y);
        TrainNumberRenderer.drawCentered(canvas, font.deriveFont(Font.BOLD, TIMER_FONT_SIZE), remainingSeconds, center);
    }

    // 승객 수 카운터와 헷갈리지 않게 남은 시간은 어두운 원 위에 그린다.
    private static void drawTimerBadge(Graphics2D canvas, int centerX) {
        int diameter = TIMER_BADGE_RADIUS * 2;
        canvas.setColor(TIMER_BADGE_FILL);
        canvas.fillOval(centerX - TIMER_BADGE_RADIUS, TIMER_CENTER_Y - TIMER_BADGE_RADIUS, diameter, diameter);
    }
}
