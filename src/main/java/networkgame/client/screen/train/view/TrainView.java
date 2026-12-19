package networkgame.client.screen.train.view;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.*;
import networkgame.client.screen.train.model.TrainPlayer;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.game.train.carriage.TrainCarriage;
import networkgame.game.train.carriage.TrainPerspective;
import networkgame.protocol.Direction;
import networkgame.protocol.PassengerState;

/** 열차 승객 세기 화면. 2×2 칸마다 참가자 한 명의 객차를 그 참가자를 따라가며 그린다. 빈 칸은 배경색으로 둔다. */
public final class TrainView extends JPanel {

    // 출처: resources/train/layout.json의 camera. 한 칸에 보이는 객차 영역이다.
    private static final int CELL_WIDTH = TrainCamera.VIEW_WIDTH;
    private static final int CELL_HEIGHT = 720;
    private static final int GRID_COLUMNS = 2;
    private static final int GRID_ROWS = 2;
    private static final int GRID_WIDTH = CELL_WIDTH * GRID_COLUMNS;
    private static final int GRID_HEIGHT = CELL_HEIGHT * GRID_ROWS;
    // 출처: resources/train/layout.json의 player. 객차 픽셀 기준이다.
    private static final int SPRITE_SIZE = 147;
    // 출처: layout.json의 player.footCircle. 서 있는 그림의 발은 가운데보다 보는 방향 쪽으로 치우쳐 있고
    // 발바닥이 그림 바닥보다 위에 있어서, 원 중심을 그만큼 옮겨 발이 원 안에 오게 한다.
    private static final double FOOT_CIRCLE_WIDTH = 90;
    private static final double FOOT_CIRCLE_HEIGHT = 26;
    private static final double FOOT_CIRCLE_CENTER_OFFSET_X = 16.5;
    private static final double FOOT_CIRCLE_CENTER_RISE = 14;
    private static final Color FOOT_CIRCLE_LINE = new Color(0xD6, 0x34, 0x34);
    private static final Color FOOT_CIRCLE_FILL = new Color(0xD6, 0x34, 0x34, 90);
    private static final BasicStroke FOOT_CIRCLE_STROKE = new BasicStroke(4);
    // 로비와 같은 빠르기다. 로비는 16ms 프레임 3번마다 걷기 그림을 넘긴다.
    private static final long RUN_FRAME_NANOS = 48_000_000;
    // 카운터는 카메라를 따라가지 않고 내 칸 오른쪽 위에 고정한다. 칸 픽셀 기준이다.
    private static final int COUNTER_CENTER_X = CELL_WIDTH - 110;
    private static final int COUNTER_TOP = 54;
    private static final int COUNTER_HEIGHT = 172;
    private static final int COUNTER_ARROW_SCALE = 2;
    private static final float COUNTER_FONT_SIZE = 84f;
    // 판 없이 객차 위에 바로 그리므로 숫자에 어두운 외곽선을 둘러 밝은 배경에서도 읽히게 한다.
    private static final Color COUNTER_TEXT_OUTLINE = new Color(0x3A, 0x1E, 0x0E);
    private static final BasicStroke COUNTER_TEXT_STROKE =
            new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    // 화살표는 그림이라 획을 둘 수 없어, 한 색으로 칠한 복사본을 이만큼씩 여덟 방향으로 밀어 그려 외곽선을 만든다.
    private static final int COUNTER_ARROW_OUTLINE = 3;
    // 남은 시간은 모든 칸이 함께 보도록 위쪽 두 칸 사이에 둔다. 2×2 전체 픽셀 기준이다.
    private static final int TIMER_CENTER_X = GRID_WIDTH / 2;
    private static final int TIMER_CENTER_Y = 90;
    private static final float TIMER_FONT_SIZE = 96f;
    private static final int TIMER_BADGE_RADIUS = 72;
    private static final Color TIMER_BADGE_FILL = new Color(0x3A, 0x1E, 0x0E, 200);

    private final Map<Integer, CarriageLayer> carriages = new HashMap<>();
    private final TrainAssets trainAssets;
    private final CatSpriteLookup catSprites;
    private final int localPlayerId;
    private final Supplier<List<TrainPlayer>> participants;
    private final IntFunction<List<PassengerState>> passengersOfPlayer;
    private final IntSupplier localCount;
    private final IntSupplier remainingSeconds;
    private final BufferedImage counterUpOutline;
    private final BufferedImage counterDownOutline;

    public TrainView(
            TrainAssets trainAssets,
            CatSpriteLookup catSprites,
            int localPlayerId,
            Supplier<List<TrainPlayer>> participants,
            IntFunction<List<PassengerState>> passengersOfPlayer,
            IntSupplier localCount,
            IntSupplier remainingSeconds) {
        this.trainAssets = trainAssets;
        this.catSprites = catSprites;
        this.localPlayerId = localPlayerId;
        this.participants = participants;
        this.passengersOfPlayer = passengersOfPlayer;
        this.localCount = localCount;
        this.remainingSeconds = remainingSeconds;
        counterUpOutline = solidColorCopy(trainAssets.counterUp(), COUNTER_TEXT_OUTLINE);
        counterDownOutline = solidColorCopy(trainAssets.counterDown(), COUNTER_TEXT_OUTLINE);
        // PR #86 로딩 화면과 같은 색이라 넘어올 때 남는 영역 색이 바뀌지 않는다.
        setBackground(Color.BLACK);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            fitGridToPanel(canvas);
            // START 전에는 참가자가 없어 모든 칸이 배경색으로 남는다.
            List<TrainPlayer> players = participants.get();
            removeCarriagesOfDepartedPlayers(players);
            for (TrainPlayer player : players) {
                drawPlayerCell(canvas, player);
            }
            if (!players.isEmpty()) {
                drawTimer(canvas);
            }
        } finally {
            canvas.dispose();
        }
    }

    private void removeCarriagesOfDepartedPlayers(List<TrainPlayer> players) {
        if (carriages.size() <= players.size()) return;
        carriages.keySet().removeIf(id -> hasLeft(id, players));
    }

    private static boolean hasLeft(int playerId, List<TrainPlayer> players) {
        return players.stream().noneMatch(player -> player.playerId() == playerId);
    }

    // 이후 좌표를 칸 픽셀 그대로 쓰도록, 2×2 전체를 비율을 유지한 채 패널 가운데에 꽉 차게 맞춘다.
    private void fitGridToPanel(Graphics2D canvas) {
        double widthFitScale = (double) getWidth() / GRID_WIDTH;
        double heightFitScale = (double) getHeight() / GRID_HEIGHT;
        // 작은 쪽을 골라야 2×2 전체가 패널 밖으로 잘리지 않는다.
        double gridToPanelScale = Math.min(widthFitScale, heightFitScale);
        double marginX = (getWidth() - GRID_WIDTH * gridToPanelScale) / 2;
        double marginY = (getHeight() - GRID_HEIGHT * gridToPanelScale) / 2;

        // 이동량에 배율이 곱해지지 않게 늘리기 전에 옮긴다.
        canvas.translate(marginX, marginY);
        canvas.scale(gridToPanelScale, gridToPanelScale);
        // 줄이거나 늘린 그림과 발밑 원 테두리가 계단처럼 보이지 않게 한다.
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private void drawPlayerCell(Graphics2D canvas, TrainPlayer player) {
        Graphics2D cell = openCell(canvas, player.startOrder());
        try {
            drawCarriageScene(cell, player);
            if (isLocalPlayer(player)) {
                drawCounter(cell);
            }
        } finally {
            cell.dispose();
        }
    }

    // 칸은 START 순서대로 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래다. 나간 참가자의 칸은 비워 두어 다른 칸이 밀리지 않는다.
    // 객차가 칸 밖으로 넘치지 않게 칸 크기로 자른다.
    private static Graphics2D openCell(Graphics2D canvas, int startOrder) {
        int cellColumn = startOrder % GRID_COLUMNS;
        int cellRow = startOrder / GRID_COLUMNS;
        Graphics2D cell = (Graphics2D) canvas.create();
        cell.translate(cellColumn * CELL_WIDTH, cellRow * CELL_HEIGHT);
        cell.clipRect(0, 0, CELL_WIDTH, CELL_HEIGHT);
        return cell;
    }

    private void drawCarriageScene(Graphics2D cell, TrainPlayer player) {
        double cameraX = TrainCamera.leftXFollowing(player.x());
        CarriageLayer layer = prepareCarriage(player.playerId(), cell, cameraX);
        Graphics2D scene = (Graphics2D) cell.create();
        try {
            scene.translate(-cameraX, 0);
            layer.drawBackground(cell, scene);
            drawPlayer(scene, player);
        } finally {
            scene.dispose();
        }
    }

    private CarriageLayer prepareCarriage(int playerId, Graphics2D cell, double cameraX) {
        CarriageLayer layer = carriages.computeIfAbsent(playerId, id -> new CarriageLayer());
        layer.updatePassengerLayoutIfChanged(passengersOfPlayer.apply(playerId));
        layer.prepareBackgroundCache(cell, cameraX);
        return layer;
    }

    private record PassengerSprite(BufferedImage image, Rectangle2D bounds) {
        void draw(Graphics2D scene) {
            drawAt(scene, image, bounds.getX(), bounds.getY(), bounds.getWidth());
        }
    }

    private record CachedBackground(BufferedImage image, AffineTransform pixelsToCell) {
        void drawOn(Graphics2D cell) {
            cell.drawImage(image, pixelsToCell, null);
        }
    }

    private final class CarriageLayer {
        private List<PassengerState> passengers = List.of();
        private List<PassengerSprite> sprites = List.of();
        private double previousCameraX = Double.NaN;
        private AffineTransform previousTransform;
        private CachedBackground cachedBackground;

        void updatePassengerLayoutIfChanged(List<PassengerState> nextPassengers) {
            if (passengers.equals(nextPassengers)) return;

            passengers = List.copyOf(nextPassengers);
            sprites = preparePassengerSprites(passengers);
            cachedBackground = null;
        }

        void prepareBackgroundCache(Graphics2D cell, double cameraX) {
            AffineTransform transform = cell.getTransform();
            if (!canCacheBackground(cameraX, transform)) {
                resetCache(cameraX, transform);
                return;
            }
            if (cachedBackground == null) {
                cachedBackground = createCachedBackground(cell, cameraX, transform);
            }
        }

        void drawBackground(Graphics2D cell, Graphics2D scene) {
            if (cachedBackground == null) {
                drawCarriageAndPassengers(scene);
                return;
            }
            cachedBackground.drawOn(cell);
        }

        private boolean canCacheBackground(double cameraX, AffineTransform transform) {
            return cameraX == previousCameraX && transform.equals(previousTransform) && canReusePixels(transform);
        }

        private void resetCache(double cameraX, AffineTransform transform) {
            previousCameraX = cameraX;
            previousTransform = transform;
            cachedBackground = null;
        }

        private CachedBackground createCachedBackground(Graphics2D cell, double cameraX, AffineTransform transform) {
            double scaleX = transform.getScaleX();
            double scaleY = transform.getScaleY();
            BufferedImage image = renderBackground(cell, cameraX, scaleX, scaleY);
            return new CachedBackground(image, AffineTransform.getScaleInstance(1 / scaleX, 1 / scaleY));
        }

        private static boolean canReusePixels(AffineTransform transform) {
            // 칸의 시작점이 픽셀 사이면 원래 변환으로 그려 승객과 참가자의 위치를 맞춘다.
            return transform.getTranslateX() % 1 == 0
                    && transform.getTranslateY() % 1 == 0
                    && transform.getShearX() == 0
                    && transform.getShearY() == 0
                    && transform.getScaleX() > 0
                    && transform.getScaleY() > 0;
        }

        private BufferedImage renderBackground(Graphics2D cell, double cameraX, double scaleX, double scaleY) {
            BufferedImage result = new BufferedImage(
                    (int) Math.ceil(CELL_WIDTH * scaleX),
                    (int) Math.ceil(CELL_HEIGHT * scaleY),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D base = result.createGraphics();
            try {
                base.setRenderingHints(cell.getRenderingHints());
                base.scale(scaleX, scaleY);
                base.translate(-cameraX, 0);
                drawCarriageAndPassengers(base);
            } finally {
                base.dispose();
            }
            return result;
        }

        private void drawCarriageAndPassengers(Graphics2D scene) {
            scene.drawImage(trainAssets.carriage(), 0, 0, null);
            for (PassengerSprite sprite : sprites) sprite.draw(scene);
        }
    }

    // 숫자 위아래 화살표는 위 키로 올리고 아래 키로 내린다는 안내다.
    private void drawCounter(Graphics2D cell) {
        int downArrowTop = COUNTER_TOP + COUNTER_HEIGHT - arrowHeight(trainAssets.counterDown());
        drawCounterArrow(cell, trainAssets.counterUp(), counterUpOutline, COUNTER_TOP);
        drawCounterArrow(cell, trainAssets.counterDown(), counterDownOutline, downArrowTop);
        drawCountText(cell, COUNTER_TOP + COUNTER_HEIGHT / 2);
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

    private void drawCountText(Graphics2D cell, int centerY) {
        String countText = String.valueOf(localCount.getAsInt());
        Font font = getFont().deriveFont(Font.BOLD, COUNTER_FONT_SIZE);
        drawOutlinedGlyphs(cell, centeredGlyphs(cell, font, countText, new Point(COUNTER_CENTER_X, centerY)));
    }

    private void drawTimer(Graphics2D canvas) {
        drawTimerBadge(canvas);
        String timerText = String.valueOf(remainingSeconds.getAsInt());
        Font font = getFont().deriveFont(Font.BOLD, TIMER_FONT_SIZE);
        Point center = new Point(TIMER_CENTER_X, TIMER_CENTER_Y);
        drawOutlinedGlyphs(canvas, centeredGlyphs(canvas, font, timerText, center));
    }

    // 승객 수 카운터와 헷갈리지 않게 남은 시간은 어두운 원 위에 그린다.
    private static void drawTimerBadge(Graphics2D canvas) {
        int diameter = TIMER_BADGE_RADIUS * 2;
        canvas.setColor(TIMER_BADGE_FILL);
        canvas.fillOval(TIMER_CENTER_X - TIMER_BADGE_RADIUS, TIMER_CENTER_Y - TIMER_BADGE_RADIUS, diameter, diameter);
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
        cell.setColor(COUNTER_TEXT_OUTLINE);
        cell.setStroke(COUNTER_TEXT_STROKE);
        cell.draw(glyphs);
        cell.setColor(Color.WHITE);
        cell.fill(glyphs);
    }

    private List<PassengerSprite> preparePassengerSprites(List<PassengerState> passengers) {
        return PassengerDrawOrder.backToFront(passengers).stream()
                .map(this::preparePassengerSprite)
                .toList();
    }

    private PassengerSprite preparePassengerSprite(PassengerState passenger) {
        BufferedImage sprite = trainAssets.passengerIdle(passenger.appearance(), passenger.facingDirection());
        return new PassengerSprite(sprite, boundsOf(passenger));
    }

    private static Rectangle2D boundsOf(PassengerState passenger) {
        TrainCarriage.FootPosition foot = new TrainCarriage.FootPosition(passenger.footX(), passenger.footY());
        return TrainPerspective.passengerBounds(foot, passenger.depthY());
    }

    // 위치는 발밑 가운데라 그림 왼쪽 위는 (발X - 반 폭, 발Y - 높이)다.
    private void drawPlayer(Graphics2D cell, TrainPlayer player) {
        double spriteLeft = player.x() - SPRITE_SIZE / 2.0;
        double spriteTop = player.y() - SPRITE_SIZE;
        boolean facingLeft = player.direction() == Direction.LEFT;
        if (isLocalPlayer(player)) {
            drawFootCircle(cell, player, facingLeft);
        }
        Direction facing = facingLeft ? Direction.LEFT : Direction.RIGHT;
        long runTick = System.nanoTime() / RUN_FRAME_NANOS;
        BufferedImage sprite = catSprites.sprite(player.character(), facing, player.walking(), runTick);
        drawAt(cell, sprite, spriteLeft, spriteTop, SPRITE_SIZE);
    }

    // 발밑 원은 내 캐릭터 표시라 내 칸에만 그린다.
    private boolean isLocalPlayer(TrainPlayer player) {
        return player.playerId() == localPlayerId;
    }

    private static void drawFootCircle(Graphics2D cell, TrainPlayer player, boolean facingLeft) {
        Ellipse2D footCircle = footCircleUnder(player, facingLeft);
        cell.setColor(FOOT_CIRCLE_FILL);
        cell.fill(footCircle);
        cell.setColor(FOOT_CIRCLE_LINE);
        cell.setStroke(FOOT_CIRCLE_STROKE);
        cell.draw(footCircle);
    }

    // 걷는 그림은 발이 뛰어올라도 원은 바닥에 둔다.
    private static Ellipse2D footCircleUnder(TrainPlayer player, boolean facingLeft) {
        double centerOffsetX = facingLeft ? -FOOT_CIRCLE_CENTER_OFFSET_X : FOOT_CIRCLE_CENTER_OFFSET_X;
        double circleLeft = player.x() + centerOffsetX - FOOT_CIRCLE_WIDTH / 2;
        double circleTop = player.y() - FOOT_CIRCLE_CENTER_RISE - FOOT_CIRCLE_HEIGHT / 2;
        return new Ellipse2D.Double(circleLeft, circleTop, FOOT_CIRCLE_WIDTH, FOOT_CIRCLE_HEIGHT);
    }

    // drawImage(int, int)는 좌표를 정수로 잘라 걸을 때 흔들려서, 실수 위치를 변환 행렬로 넘긴다.
    private static void drawAt(Graphics2D cell, BufferedImage image, double left, double top, double size) {
        AffineTransform transform = AffineTransform.getTranslateInstance(left, top);
        transform.scale(size / image.getWidth(), size / image.getHeight());
        cell.drawImage(image, transform, null);
    }
}
