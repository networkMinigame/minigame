package networkgame.client.dodge.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import javax.swing.JPanel;
import networkgame.client.dodge.model.DodgePlayer;
import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DodgeView extends JPanel {
    private static final Logger log = LoggerFactory.getLogger(DodgeView.class);
    private final Supplier<List<DodgePlayer>> players;
    private final Supplier<List<DogState>> dogs;
    private final DodgeAssets assets;
    private final BiFunction<Integer, Direction, BufferedImage> catSprite;

    public DodgeView(
            Supplier<List<DodgePlayer>> players,
            Supplier<List<DogState>> dogs,
            DodgeAssets assets,
            BiFunction<Integer, Direction, BufferedImage> catSprite) {
        this.players = players;
        this.dogs = dogs;
        this.assets = assets;
        this.catSprite = catSprite;
        setBackground(new Color(36, 59, 50));
        log.debug(
                "경기 화면 생성 backgroundWidth={} backgroundHeight={}",
                assets.arena().getWidth(),
                assets.arena().getHeight());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        DodgeViewport viewport = DodgeViewport.fitToWindow(
                getWidth(),
                getHeight(),
                assets.arena().getWidth(),
                assets.arena().getHeight());
        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.drawImage(
                    assets.arena(),
                    (int) Math.round(viewport.backgroundX()),
                    (int) Math.round(viewport.backgroundY()),
                    (int) Math.round(viewport.backgroundWidth()),
                    (int) Math.round(viewport.backgroundHeight()),
                    null);
            DogWaveRenderer.draw(canvas, viewport, assets.dogs(), dogs.get());
            List<DodgePlayer> sortedPlayers = players.get().stream()
                    .sorted(Comparator.comparingDouble(DodgePlayer::y))
                    .toList();
            for (DodgePlayer player : sortedPlayers) {
                drawPlayer(canvas, viewport, player);
            }
        } finally {
            canvas.dispose();
        }
    }

    private void drawPlayer(Graphics2D canvas, DodgeViewport viewport, DodgePlayer player) {
        int size = Math.max(1, (int) Math.round(viewport.cellSize() * 0.6));
        int x = (int) Math.round(viewport.toScreenX(player.x()));
        int y = (int) Math.round(viewport.toScreenY(player.y()));
        canvas.drawImage(
                catSprite.apply(player.character(), player.direction()), x - size / 2, y - size / 2, size, size, null);
        canvas.setFont(getFont().deriveFont(Font.BOLD, (float) (viewport.cellSize() * 0.2)));
        int padding = Math.max(1, size / 10);
        int labelWidth = canvas.getFontMetrics().stringWidth(player.name()) + padding * 2;
        int labelHeight = canvas.getFontMetrics().getHeight() + padding;
        int labelX = Math.max(0, Math.min(x - labelWidth / 2, getWidth() - labelWidth));
        int labelY = Math.max(0, y - size / 2 - labelHeight - padding);
        canvas.setColor(new Color(36, 59, 50, 225));
        canvas.fillRoundRect(labelX, labelY, labelWidth, labelHeight, padding, padding);
        canvas.setColor(Color.WHITE);
        canvas.drawString(
                player.name(),
                labelX + padding,
                labelY + padding / 2 + canvas.getFontMetrics().getAscent());
    }
}
