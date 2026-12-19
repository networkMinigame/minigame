package networkgame.client.screen.dodge.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;
import networkgame.game.dodge.DodgeArena;

/** 모서리 패널에 참가자 이름과 목숨 원을 그린다. */
final class DodgeLivesRenderer {
    private static final Color BACKGROUND = new Color(24, 42, 36, 225);
    private static final Color RIM = new Color(160, 174, 166);

    private DodgeLivesRenderer() {}

    static void draw(Graphics2D canvas, List<DodgeLivesPanel> panels) {
        for (DodgeLivesPanel panel : panels) {
            Rectangle bounds = panel.bounds();
            canvas.setColor(BACKGROUND);
            canvas.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, panel.diameter(), panel.diameter());
            drawPlayerName(canvas, panel);
            drawLifeCircles(canvas, panel);
        }
    }

    private static void drawLifeCircles(Graphics2D canvas, DodgeLivesPanel panel) {
        int y = panel.bounds().y + panel.padding();
        int diameter = panel.diameter();
        for (int i = 0; i < DodgeArena.INITIAL_LIVES; i++) {
            int x = panel.circleX(i);
            canvas.setColor(i < panel.dodgePlayer().lives() ? Color.WHITE : Color.BLACK);
            canvas.fillOval(x, y, diameter, diameter);
            canvas.setColor(RIM);
            canvas.drawOval(x, y, diameter, diameter);
        }
    }

    private static void drawPlayerName(Graphics2D canvas, DodgeLivesPanel panel) {
        String name = panel.dodgePlayer().name();
        canvas.setFont(fitNameFont(canvas, name, panel.nameWidth(), panel.diameter()));
        FontMetrics metrics = canvas.getFontMetrics();
        int centerY = panel.bounds().y + panel.diameter();
        int baseline = centerY + (metrics.getAscent() - metrics.getDescent()) / 2;
        canvas.setColor(Color.WHITE);
        canvas.drawString(name, panel.bounds().x + panel.padding(), baseline);
    }

    /** 긴 닉네임은 목숨 원을 제외한 공간에 맞춰 축소한다. */
    private static Font fitNameFont(Graphics2D canvas, String name, int width, int fontSize) {
        Font font = canvas.getFont().deriveFont(Font.BOLD, (float) fontSize);
        int textWidth = canvas.getFontMetrics(font).stringWidth(name);
        if (textWidth <= width) return font;
        return font.deriveFont((float) fontSize * width / textWidth);
    }
}
