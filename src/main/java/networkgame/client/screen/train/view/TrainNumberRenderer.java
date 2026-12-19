package networkgame.client.screen.train.view;

import java.awt.*;

final class TrainNumberRenderer {
    // 판 없이 객차 위에 바로 그리므로 숫자에 어두운 외곽선을 둘러 밝은 배경에서도 읽히게 한다.
    static final Color OUTLINE = new Color(0x3A, 0x1E, 0x0E);
    private static final BasicStroke STROKE = new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private TrainNumberRenderer() {}

    static void drawCentered(Graphics2D graphics, Font font, int value, Point center) {
        Shape glyphs = centeredGlyphs(graphics, font, String.valueOf(value), center);
        drawOutlinedGlyphs(graphics, glyphs);
    }

    // 글자 높이의 가운데가 center에 오도록 기준선을 내린다.
    private static Shape centeredGlyphs(Graphics2D graphics, Font font, String text, Point center) {
        FontMetrics metrics = graphics.getFontMetrics(font);
        int textLeft = center.x - metrics.stringWidth(text) / 2;
        int baseline = center.y + (metrics.getAscent() - metrics.getDescent()) / 2;
        return font.createGlyphVector(graphics.getFontRenderContext(), text).getOutline(textLeft, baseline);
    }

    // 외곽선을 먼저 그려 흰 글자 안쪽을 덮지 않게 한다.
    private static void drawOutlinedGlyphs(Graphics2D cell, Shape glyphs) {
        cell.setColor(OUTLINE);
        cell.setStroke(STROKE);
        cell.draw(glyphs);
        cell.setColor(Color.WHITE);
        cell.fill(glyphs);
    }
}
