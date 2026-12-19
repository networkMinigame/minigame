package networkgame.client.screen.dodge.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import javax.swing.JPanel;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.view.StaticBackground;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DodgeView extends JPanel {
    private final StaticBackground staticBackground = new StaticBackground();
    private static final Color GRID_OUTLINE = new Color(36, 59, 32, 160);
    private static final Color GRID_COLOR = new Color(255, 255, 240, 225);
    private static final float GRID_LINE_WIDTH_CELLS = 0.05f;
    private static final float MIN_GRID_LINE_PIXELS = 3f;
    private static final float OUTLINE_WIDTH_PIXELS = 1f;
    private static final Logger log = LoggerFactory.getLogger(DodgeView.class);
    private final Supplier<List<DodgePlayer>> dodgePlayerSupplier;
    private final Supplier<List<DogState>> dogStateSupplier;
    private final DodgeAssets dodgeAssets;
    private final BiFunction<Integer, Direction, BufferedImage> catSpriteLookup;

    public DodgeView(
            Supplier<List<DodgePlayer>> dodgePlayerSupplier,
            Supplier<List<DogState>> dogStateSupplier,
            DodgeAssets dodgeAssets,
            BiFunction<Integer, Direction, BufferedImage> catSpriteLookup) {
        this.dodgePlayerSupplier = dodgePlayerSupplier;
        this.dogStateSupplier = dogStateSupplier;
        this.dodgeAssets = dodgeAssets;
        this.catSpriteLookup = catSpriteLookup;
        setBackground(new Color(36, 59, 50));
        log.debug(
                "경기 화면 생성 backgroundWidth={} backgroundHeight={}",
                dodgeAssets.arenaImage().getWidth(),
                dodgeAssets.arenaImage().getHeight());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        DodgeViewport viewport = DodgeViewport.fitToWindow(
                getWidth(),
                getHeight(),
                dodgeAssets.arenaImage().getWidth(),
                dodgeAssets.arenaImage().getHeight());
        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            staticBackground.paint(canvas, this, base -> drawArena(base, viewport));
            DogWaveRenderer.draw(canvas, viewport, dodgeAssets.dogSprites(), dogStateSupplier.get());
            List<DodgePlayer> currentPlayers = dodgePlayerSupplier.get();
            List<DodgePlayer> sortedPlayers = currentPlayers.stream()
                    .sorted(Comparator.comparingDouble(DodgePlayer::y))
                    .toList();
            List<DodgeLivesPanel> panels = DodgeLivesPanel.layout(currentPlayers, getWidth(), getHeight());
            for (DodgePlayer player : sortedPlayers) {
                drawPlayer(canvas, viewport, player, panels);
            }
            DodgeLivesRenderer.draw(canvas, panels);
        } finally {
            canvas.dispose();
        }
    }

    private void drawArena(Graphics2D canvas, DodgeViewport viewport) {
        canvas.drawImage(
                dodgeAssets.arenaImage(),
                (int) Math.round(viewport.backgroundX()),
                (int) Math.round(viewport.backgroundY()),
                (int) Math.round(viewport.backgroundWidth()),
                (int) Math.round(viewport.backgroundHeight()),
                null);
        drawGrid(canvas, viewport);
    }

    private static Path2D createGridPath(DodgeViewport viewport) {
        int cells = DodgeArena.GRID_SIZE;
        double left = viewport.toScreenX(0);
        double top = viewport.toScreenY(0);
        double right = viewport.toScreenX(cells);
        double bottom = viewport.toScreenY(cells);
        Path2D grid = new Path2D.Double();
        for (int i = 0; i <= cells; i++) {
            double x = viewport.toScreenX(i);
            double y = viewport.toScreenY(i);
            grid.moveTo(x, top);
            grid.lineTo(x, bottom);
            grid.moveTo(left, y);
            grid.lineTo(right, y);
        }
        return grid;
    }

    private static void drawGrid(Graphics2D canvas, DodgeViewport viewport) {
        Path2D grid = createGridPath(viewport);
        Graphics2D floor = (Graphics2D) canvas.create();
        try {
            floor.clip(grid.getBounds2D());
            floor.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float lineWidth = Math.max(MIN_GRID_LINE_PIXELS, (float) viewport.cellSize() * GRID_LINE_WIDTH_CELLS);
            floor.setColor(GRID_OUTLINE);
            floor.setStroke(new BasicStroke(lineWidth + 2 * OUTLINE_WIDTH_PIXELS));
            floor.draw(grid);
            floor.setColor(GRID_COLOR);
            floor.setStroke(new BasicStroke(lineWidth));
            floor.draw(grid);
        } finally {
            floor.dispose();
        }
    }

    private void drawPlayer(
            Graphics2D canvas, DodgeViewport viewport, DodgePlayer player, List<DodgeLivesPanel> panels) {
        int size = Math.max(1, (int) Math.round(viewport.cellSize() * 0.6));
        int x = (int) Math.round(viewport.toScreenX(player.x()));
        int y = (int) Math.round(viewport.toScreenY(player.y()));
        Rectangle spriteBounds = new Rectangle(x - size / 2, y - size / 2, size, size);
        canvas.drawImage(spriteFor(player), spriteBounds.x, spriteBounds.y, size, size, null);
        if (player.isEliminated()) return;
        canvas.setFont(getFont().deriveFont(Font.BOLD, (float) (viewport.cellSize() * 0.2)));
        drawPlayerLabel(canvas, player.name(), spriteBounds, panels);
    }

    private BufferedImage spriteFor(DodgePlayer player) {
        if (player.isEliminated()) return dodgeAssets.eliminatedCatImage();
        if (player.invulnerable()) return dodgeAssets.stunnedCatImages().get(player.character());
        return catSpriteLookup.apply(player.character(), player.direction());
    }

    private void drawPlayerLabel(Graphics2D canvas, String name, Rectangle sprite, List<DodgeLivesPanel> panels) {
        int padding = Math.max(1, sprite.width / 10);
        Rectangle label = labelAbove(canvas, name, sprite, padding);
        if (overlapsPanel(label, panels)) {
            int bottom = sprite.y + sprite.height + padding;
            label.y = Math.clamp(bottom, 0, Math.max(0, getHeight() - label.height));
        }
        drawLabel(canvas, name, label, padding);
    }

    private Rectangle labelAbove(Graphics2D canvas, String name, Rectangle sprite, int padding) {
        int labelWidth = canvas.getFontMetrics().stringWidth(name) + padding * 2;
        int labelHeight = canvas.getFontMetrics().getHeight() + padding;
        int labelX = Math.max(0, Math.min((int) sprite.getCenterX() - labelWidth / 2, getWidth() - labelWidth));
        int labelY = Math.max(0, sprite.y - labelHeight - padding);
        return new Rectangle(labelX, labelY, labelWidth, labelHeight);
    }

    private static boolean overlapsPanel(Rectangle label, List<DodgeLivesPanel> panels) {
        return panels.stream().anyMatch(panel -> panel.bounds().intersects(label));
    }

    private static void drawLabel(Graphics2D canvas, String name, Rectangle label, int padding) {
        canvas.setColor(new Color(36, 59, 50, 225));
        canvas.fillRoundRect(label.x, label.y, label.width, label.height, padding, padding);
        canvas.setColor(Color.WHITE);
        canvas.drawString(
                name,
                label.x + padding,
                label.y + padding / 2 + canvas.getFontMetrics().getAscent());
    }
}
