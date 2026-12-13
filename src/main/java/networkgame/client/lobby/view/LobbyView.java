package networkgame.client.lobby.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.JPanel;
import networkgame.client.lobby.model.Player;
import networkgame.client.lobby.view.assets.LobbyAssets;

/**
 * 로비 지도와 플레이어들을 그린다. 플레이어 목록은 읽기 함수로만 받아서 상태를 바꿀 수 없다.
 * <p>지도는 비율을 유지한 채 패널에 꽉 차게 늘리거나 줄이고, 남는 곳은 배경색으로 둔다.
 */
public final class LobbyView extends JPanel {
    // 처음 창 크기. 지도 그림(1672×941)과 같은 16:9 비율이다.
    private static final Dimension PREFERRED_SIZE = new Dimension(1000, 563);
    // 화면 갱신 3번(약 48ms)마다 걷기 그림을 한 장 넘긴다.
    private static final int FRAMES_PER_SPRITE = 3;

    private static final float NAME_FONT_SIZE = 22f;
    // 이름표는 머리 위 27px에서 시작해서 높이가 30px이라 머리에 3px 걸친다.
    private static final int LABEL_RISE = 27;
    private static final int LABEL_HEIGHT = 30;
    private static final int LABEL_PADDING_X = 12;
    private static final int LABEL_BASELINE = 23;
    private static final int LABEL_CORNER = 16;
    // INK에 투명도 225를 준 색.
    private static final Color LABEL_BACKGROUND = new Color(36, 59, 50, 225);
    private static final BasicStroke READY_CHECK_STROKE =
            new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    // 그릴 때마다 부른다. 부를 때마다 그 시점의 목록 복사본을 돌려준다.
    private final Supplier<List<Player>> players;
    private final LobbyAssets assets;
    private long animationTick;
    private boolean arena;

    public LobbyView(Supplier<List<Player>> players, LobbyAssets assets) {
        this.players = players;
        this.assets = assets;
        setBackground(LobbyStyle.INK);
        setPreferredSize(PREFERRED_SIZE);
    }

    /** 걷기 그림을 한 단계 넘기고 다시 그려 달라고 요청한다. 실제로 그리는 건 Swing이 나중에 한다. */
    public void renderFrame() {
        animationTick++;
        repaint();
    }

    /** 좌표계는 유지하고 배경을 어깨빵 경기장으로 전환한다. EDT에서 호출한다. */
    public void showArena() {
        arena = true;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            fitMapToPanel(canvas);
            canvas.drawImage(
                    arena ? assets.arena() : assets.map(),
                    0,
                    0,
                    assets.map().getWidth(),
                    assets.map().getHeight(),
                    null);
            drawPlayers(canvas);
        } finally {
            canvas.dispose();
        }
    }

    // 이후에 그리는 좌표를 지도 픽셀 좌표 그대로 쓸 수 있게, 지도가 비율을 유지한 채 패널 가운데에 꽉 차도록 옮기고 늘린다.
    private void fitMapToPanel(Graphics2D canvas) {
        int mapWidth = assets.map().getWidth();
        int mapHeight = assets.map().getHeight();
        double scale = Math.min((double) getWidth() / mapWidth, (double) getHeight() / mapHeight);
        canvas.translate((getWidth() - mapWidth * scale) / 2, (getHeight() - mapHeight * scale) / 2);
        canvas.scale(scale, scale);
        canvas.clipRect(0, 0, mapWidth, mapHeight);
        // 늘리거나 줄인 그림과 이름표 모서리가 계단처럼 보이지 않게 한다.
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    // 앞(아래)에 선 고양이가 뒤 고양이를 가리도록 y가 작은 순서대로 그린다.
    private void drawPlayers(Graphics2D canvas) {
        canvas.setFont(getFont().deriveFont(Font.BOLD, NAME_FONT_SIZE));
        players.get().stream().sorted(Comparator.comparingDouble(Player::y)).forEach(player -> {
            drawSprite(canvas, player);
            drawNameLabel(canvas, player);
        });
    }

    // 좌표가 고양이 발밑 가운데라서 그림의 왼쪽 위는 (x - 반 폭, y - 높이)다.
    private void drawSprite(Graphics2D canvas, Player player) {
        int size = Player.CAT_SIZE;
        int x = (int) Math.round(player.x());
        int y = (int) Math.round(player.y());
        canvas.drawImage(
                assets.sprite(
                        player.character(), player.direction(), player.walking(), animationTick / FRAMES_PER_SPRITE),
                x - size / 2,
                y - size,
                size,
                size,
                null);
    }

    private void drawNameLabel(Graphics2D canvas, Player player) {
        int x = (int) Math.round(player.x());
        int y = (int) Math.round(player.y());
        int width = canvas.getFontMetrics().stringWidth(player.name()) + LABEL_PADDING_X * 2;
        int left = x - width / 2;
        int top = y - Player.CAT_SIZE - LABEL_RISE;
        canvas.setColor(LABEL_BACKGROUND);
        canvas.fillRoundRect(left, top, width, LABEL_HEIGHT, LABEL_CORNER, LABEL_CORNER);
        canvas.setColor(LobbyStyle.PAPER);
        canvas.drawString(player.name(), left + LABEL_PADDING_X, top + LABEL_BASELINE);
        if (!player.ready()) {
            return;
        }
        drawReadyCheck(canvas, ReadyCheckMark.rightOfLabel(left, top, width, LABEL_HEIGHT));
    }

    // 지도 위에서도 보이도록 밝은 원을 깔고 그 위에 초록색 체크를 그린다.
    private void drawReadyCheck(Graphics2D canvas, ReadyCheckMark mark) {
        canvas.setColor(LobbyStyle.PAPER);
        canvas.fillOval(mark.circleLeft(), mark.circleTop(), mark.circleDiameter(), mark.circleDiameter());
        canvas.setColor(LobbyStyle.READY_CHECK_GREEN);
        Stroke previousStroke = canvas.getStroke();
        canvas.setStroke(READY_CHECK_STROKE);
        int[] strokeXs = mark.checkStrokeXs();
        canvas.drawPolyline(strokeXs, mark.checkStrokeYs(), strokeXs.length);
        canvas.setStroke(previousStroke);
    }
}
