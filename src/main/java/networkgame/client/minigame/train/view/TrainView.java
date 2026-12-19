package networkgame.client.minigame.train.view;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import javax.swing.*;
import networkgame.client.minigame.train.model.TrainPlayer;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.game.train.TrainCarriage;
import networkgame.game.train.TrainPerspective;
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

    private final TrainAssets trainAssets;
    private final CatSpriteLookup catSprites;
    private final int localPlayerId;
    private final Supplier<List<TrainPlayer>> participants;
    private final IntFunction<List<PassengerState>> passengersOfPlayer;

    public TrainView(
            TrainAssets trainAssets,
            CatSpriteLookup catSprites,
            int localPlayerId,
            Supplier<List<TrainPlayer>> participants,
            IntFunction<List<PassengerState>> passengersOfPlayer) {
        this.trainAssets = trainAssets;
        this.catSprites = catSprites;
        this.localPlayerId = localPlayerId;
        this.participants = participants;
        this.passengersOfPlayer = passengersOfPlayer;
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
            for (TrainPlayer player : participants.get()) {
                drawPlayerCell(canvas, player);
            }
        } finally {
            canvas.dispose();
        }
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
            followWithCamera(cell, player);
            drawCarriageScene(cell, player);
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

    // 카메라가 오른쪽으로 가면 객차는 왼쪽으로 밀려 보이므로 반대 방향으로 옮긴다.
    // 이후에는 layout.json의 좌표(객차 픽셀)를 그대로 넣어 그린다.
    private static void followWithCamera(Graphics2D cell, TrainPlayer player) {
        cell.translate(-TrainCamera.leftXFollowing(player.x()), 0);
    }

    private void drawCarriageScene(Graphics2D cell, TrainPlayer player) {
        cell.drawImage(trainAssets.carriage(), 0, 0, null);
        drawPassengers(cell, passengersOfPlayer.apply(player.playerId()));
        drawPlayer(cell, player);
    }

    private void drawPassengers(Graphics2D cell, List<PassengerState> passengers) {
        for (PassengerState passenger : PassengerDrawOrder.backToFront(passengers)) {
            drawPassenger(cell, passenger);
        }
    }

    private void drawPassenger(Graphics2D cell, PassengerState passenger) {
        Rectangle2D bounds = boundsOf(passenger);
        BufferedImage sprite = trainAssets.passengerIdle(passenger.appearance(), passenger.facingDirection());
        drawAt(cell, sprite, bounds.getX(), bounds.getY(), bounds.getWidth());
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
