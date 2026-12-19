package networkgame.client.screen.result.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.IntFunction;
import javax.swing.JPanel;
import networkgame.client.screen.result.model.ResultEntry;

/** 게임과 관계없이 참가자별 순위와 기존 캐릭터 이미지를 단상 위에 표시한다. */
public final class ResultView extends JPanel {
    private static final int SCENE_WIDTH = 960;
    private static final int SCENE_HEIGHT = 540;
    private static final int STEP_WIDTH = 160;
    private static final int STEP_GAP = 12;
    private static final int STEP_BASELINE = 458;
    private static final int CAT_SIZE = 118;
    private static final int CAT_STEP_OVERLAP = 4;
    private static final float TITLE_FONT_SIZE = 44f;
    private static final int TITLE_BASELINE = 102;
    private static final int SHADOW_SIDE_MARGIN = 12;
    private static final int SHADOW_OVERLAP = 4;
    private static final int SHADOW_HEIGHT = 18;
    private static final int SHADOW_CORNER = 12;
    private static final int STEP_CORNER = 15;
    private static final int HIGHLIGHT_SIDE_MARGIN = 4;
    private static final int HIGHLIGHT_TOP_MARGIN = 3;
    private static final int HIGHLIGHT_HEIGHT = 7;
    private static final int HIGHLIGHT_CORNER = 7;
    private static final float RANK_FONT_SIZE = 30f;
    private static final int RANK_BOTTOM_MARGIN = 39;
    private static final int NAME_SIDE_MARGIN = 10;
    private static final float NAME_FONT_SIZE = 19f;
    private static final int NAME_BOTTOM_MARGIN = 14;
    private static final Color BACKGROUND = new Color(22, 32, 40);
    private static final Color TEXT = new Color(247, 244, 234);
    private static final Color STEP_SHADOW = new Color(13, 22, 28);
    private static final Color STEP_TEXT = new Color(22, 29, 34);
    private static final Color GOLD_STEP = new Color(239, 188, 87);
    private static final Color SILVER_STEP = new Color(188, 203, 211);
    private static final Color BRONZE_STEP = new Color(199, 146, 111);
    private static final Color OTHER_STEP = new Color(141, 166, 165);

    private final List<ResultEntry> resultEntries;
    private final IntFunction<BufferedImage> catSpriteLookup;

    /**
     * @param results 서버가 확정한 참가자별 순위
     * @param catSpriteLookup 미리 읽어 둔 이미지에서 캐릭터 번호에 해당하는 정면 고양이를 찾는 함수
     */
    public ResultView(List<ResultEntry> results, IntFunction<BufferedImage> catSpriteLookup) {
        this.resultEntries = ResultPodium.inDisplayOrder(results);
        this.catSpriteLookup = catSpriteLookup;
        setBackground(BACKGROUND);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0 || getHeight() <= 0) return;

        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            configureRendering(canvas);
            fitSceneToView(canvas);
            drawTitle(canvas);
            drawPodium(canvas);
        } finally {
            canvas.dispose();
        }
    }

    private static void configureRendering(Graphics2D canvas) {
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    private void fitSceneToView(Graphics2D canvas) {
        double scale = Math.min((double) getWidth() / SCENE_WIDTH, (double) getHeight() / SCENE_HEIGHT);
        canvas.translate((getWidth() - SCENE_WIDTH * scale) / 2, (getHeight() - SCENE_HEIGHT * scale) / 2);
        canvas.scale(scale, scale);
    }

    private void drawTitle(Graphics2D canvas) {
        canvas.setColor(TEXT);
        canvas.setFont(getFont().deriveFont(Font.BOLD, TITLE_FONT_SIZE));
        drawCenteredText(canvas, "경기 결과", SCENE_WIDTH / 2, TITLE_BASELINE);
    }

    private void drawPodium(Graphics2D canvas) {
        if (resultEntries.isEmpty()) return;

        int totalWidth = resultEntries.size() * (STEP_WIDTH + STEP_GAP) - STEP_GAP;
        int left = (SCENE_WIDTH - totalWidth) / 2;
        canvas.setColor(STEP_SHADOW);
        canvas.fillRoundRect(
                left - SHADOW_SIDE_MARGIN,
                STEP_BASELINE - SHADOW_OVERLAP,
                totalWidth + 2 * SHADOW_SIDE_MARGIN,
                SHADOW_HEIGHT,
                SHADOW_CORNER,
                SHADOW_CORNER);

        for (ResultEntry entry : resultEntries) {
            drawParticipantOnPodium(canvas, entry, left);
            left += STEP_WIDTH + STEP_GAP;
        }
    }

    private void drawParticipantOnPodium(Graphics2D canvas, ResultEntry entry, int left) {
        int height = ResultPodium.stepHeight(entry.rank());
        int top = STEP_BASELINE - height;
        int centerX = left + STEP_WIDTH / 2;
        drawStep(canvas, entry.rank(), left, top, height);
        drawCat(canvas, entry.character(), centerX, top);
        drawRank(canvas, entry.rank(), centerX);
        drawPlayerName(canvas, entry.playerName(), centerX);
    }

    private static void drawStep(Graphics2D canvas, int rank, int left, int top, int height) {
        Color stepColor = colorForRank(rank);
        canvas.setColor(stepColor);
        canvas.fillRoundRect(left, top, STEP_WIDTH, height, STEP_CORNER, STEP_CORNER);
        canvas.setColor(stepColor.brighter());
        canvas.fillRoundRect(
                left + HIGHLIGHT_SIDE_MARGIN,
                top + HIGHLIGHT_TOP_MARGIN,
                STEP_WIDTH - 2 * HIGHLIGHT_SIDE_MARGIN,
                HIGHLIGHT_HEIGHT,
                HIGHLIGHT_CORNER,
                HIGHLIGHT_CORNER);
    }

    private void drawRank(Graphics2D canvas, int rank, int centerX) {
        canvas.setColor(STEP_TEXT);
        canvas.setFont(getFont().deriveFont(Font.BOLD, RANK_FONT_SIZE));
        drawCenteredText(canvas, rank + "위", centerX, STEP_BASELINE - RANK_BOTTOM_MARGIN);
    }

    private void drawCat(Graphics2D canvas, int character, int centerX, int stepTop) {
        BufferedImage sprite = catSpriteLookup.apply(character);
        if (sprite == null) return;

        double scale = fitCatScale(sprite);
        int width = Math.max(1, (int) Math.round(sprite.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(sprite.getHeight() * scale));
        canvas.drawImage(sprite, centerX - width / 2, stepTop - height + CAT_STEP_OVERLAP, width, height, null);
    }

    private static double fitCatScale(BufferedImage sprite) {
        return (double) CAT_SIZE / Math.max(sprite.getWidth(), sprite.getHeight());
    }

    private void drawPlayerName(Graphics2D canvas, String name, int centerX) {
        canvas.setColor(STEP_TEXT);
        canvas.setFont(fitPlayerNameFont(canvas, name));
        drawCenteredText(canvas, name, centerX, STEP_BASELINE - NAME_BOTTOM_MARGIN);
    }

    private Font fitPlayerNameFont(Graphics2D canvas, String name) {
        int maxWidth = STEP_WIDTH - 2 * NAME_SIDE_MARGIN;
        Font font = getFont().deriveFont(Font.BOLD, NAME_FONT_SIZE);
        int nameWidth = canvas.getFontMetrics(font).stringWidth(name);
        if (nameWidth > maxWidth) {
            return font.deriveFont(font.getSize2D() * maxWidth / nameWidth);
        }
        return font;
    }

    private static void drawCenteredText(Graphics2D canvas, String text, int centerX, int baseline) {
        int width = canvas.getFontMetrics().stringWidth(text);
        canvas.drawString(text, centerX - width / 2, baseline);
    }

    private static Color colorForRank(int rank) {
        return switch (rank) {
            case 1 -> GOLD_STEP;
            case 2 -> SILVER_STEP;
            case 3 -> BRONZE_STEP;
            default -> OTHER_STEP;
        };
    }
}
