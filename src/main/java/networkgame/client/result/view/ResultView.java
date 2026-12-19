package networkgame.client.result.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.IntFunction;
import javax.swing.JPanel;
import networkgame.client.result.model.ResultEntry;

/** 게임과 관계없이 참가자별 순위와 기존 캐릭터 이미지를 단상 위에 표시한다. */
public final class ResultView extends JPanel {
    private static final int SCENE_WIDTH = 960;
    private static final int SCENE_HEIGHT = 540;
    private static final int STEP_WIDTH = 160;
    private static final int STEP_GAP = 12;
    private static final int STEP_BASELINE = 458;
    private static final int CAT_SIZE = 118;
    private static final Color BACKGROUND = new Color(22, 32, 40);
    private static final Color TEXT = new Color(247, 244, 234);
    private static final Color STEP_SHADOW = new Color(13, 22, 28);

    private final List<ResultEntry> entries;
    private final IntFunction<BufferedImage> catSprite;

    /**
     * @param results 서버가 확정한 참가자별 순위
     * @param catSprite 미리 읽어 둔 이미지에서 캐릭터 번호에 해당하는 정면 고양이를 찾는 함수
     */
    public ResultView(List<ResultEntry> results, IntFunction<BufferedImage> catSprite) {
        this.entries = ResultPodium.inDisplayOrder(results);
        this.catSprite = catSprite;
        setBackground(BACKGROUND);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0 || getHeight() <= 0) return;

        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            double scale = Math.min((double) getWidth() / SCENE_WIDTH, (double) getHeight() / SCENE_HEIGHT);
            canvas.translate((getWidth() - SCENE_WIDTH * scale) / 2, (getHeight() - SCENE_HEIGHT * scale) / 2);
            canvas.scale(scale, scale);
            canvas.setColor(TEXT);
            canvas.setFont(getFont().deriveFont(Font.BOLD, 44f));
            drawCenteredText(canvas, "경기 결과", SCENE_WIDTH / 2, 102);
            drawPodium(canvas);
        } finally {
            canvas.dispose();
        }
    }

    private void drawPodium(Graphics2D canvas) {
        if (entries.isEmpty()) return;

        int totalWidth = entries.size() * (STEP_WIDTH + STEP_GAP) - STEP_GAP;
        int left = (SCENE_WIDTH - totalWidth) / 2;
        canvas.setColor(STEP_SHADOW);
        canvas.fillRoundRect(left - 12, STEP_BASELINE - 4, totalWidth + 24, 18, 12, 12);

        for (ResultEntry entry : entries) {
            drawParticipantOnPodium(canvas, entry, left);
            left += STEP_WIDTH + STEP_GAP;
        }
    }

    private void drawParticipantOnPodium(Graphics2D canvas, ResultEntry entry, int left) {
        int height = ResultPodium.stepHeight(entry.rank());
        int top = STEP_BASELINE - height;
        int centerX = left + STEP_WIDTH / 2;
        Color stepColor = colorForRank(entry.rank());
        canvas.setColor(stepColor);
        canvas.fillRoundRect(left, top, STEP_WIDTH, height, 15, 15);
        canvas.setColor(stepColor.brighter());
        canvas.fillRoundRect(left + 4, top + 3, STEP_WIDTH - 8, 7, 7, 7);
        drawCat(canvas, entry.character(), centerX, top);

        canvas.setColor(new Color(22, 29, 34));
        canvas.setFont(getFont().deriveFont(Font.BOLD, 30f));
        drawCenteredText(canvas, entry.rank() + "위", centerX, STEP_BASELINE - 39);
        drawPlayerName(canvas, entry.playerName(), centerX);
    }

    private void drawCat(Graphics2D canvas, int character, int centerX, int stepTop) {
        BufferedImage sprite = catSprite.apply(character);
        if (sprite == null) return;

        double scale = (double) CAT_SIZE / Math.max(sprite.getWidth(), sprite.getHeight());
        int width = Math.max(1, (int) Math.round(sprite.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(sprite.getHeight() * scale));
        canvas.drawImage(sprite, centerX - width / 2, stepTop - height + 4, width, height, null);
    }

    private void drawPlayerName(Graphics2D canvas, String name, int centerX) {
        int maxWidth = STEP_WIDTH - 20;
        Font font = getFont().deriveFont(Font.BOLD, 19f);
        int nameWidth = canvas.getFontMetrics(font).stringWidth(name);
        if (nameWidth > maxWidth) {
            font = font.deriveFont(font.getSize2D() * maxWidth / nameWidth);
        }
        canvas.setFont(font);
        drawCenteredText(canvas, name, centerX, STEP_BASELINE - 14);
    }

    private static void drawCenteredText(Graphics2D canvas, String text, int centerX, int baseline) {
        int width = canvas.getFontMetrics().stringWidth(text);
        canvas.drawString(text, centerX - width / 2, baseline);
    }

    private static Color colorForRank(int rank) {
        return switch (rank) {
            case 1 -> new Color(239, 188, 87);
            case 2 -> new Color(188, 203, 211);
            case 3 -> new Color(199, 146, 111);
            default -> new Color(141, 166, 165);
        };
    }
}
