package networkgame.client.minigame.train.view;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import networkgame.client.minigame.train.model.TrainPlayer;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.game.train.Passenger;
import networkgame.protocol.Direction;

/** 열차 승객 세기 화면. 2×2로 나눠 왼쪽 위 칸에 내 시점을 그리고, 나머지는 배경색으로 둔다. */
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
    private final Supplier<TrainPlayer> localPlayer;
    private final Supplier<List<Passenger>> localPlayerPassengers;

    public TrainView(
            TrainAssets trainAssets,
            Supplier<TrainPlayer> localPlayer,
            Supplier<List<Passenger>> localPlayerPassengers) {
        this.trainAssets = trainAssets;
        this.localPlayer = localPlayer;
        this.localPlayerPassengers = localPlayerPassengers;
        // PR #86 로딩 화면과 같은 색이라 넘어올 때 남는 영역 색이 바뀌지 않는다.
        setBackground(Color.BLACK);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        // START 전에는 그릴 플레이어가 없다.
        TrainPlayer player = localPlayer.get();
        if (player == null) {
            return;
        }
        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            fitGridToPanel(canvas);
            drawLocalPlayerCell(canvas, player, localPlayerPassengers.get());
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
        // 줄이거나 늘린 그림이 계단처럼 보이지 않게 한다.
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    // 객차가 칸 밖으로 넘치지 않게 자른다.
    private void drawLocalPlayerCell(Graphics2D canvas, TrainPlayer player, List<Passenger> passengers) {
        Graphics2D cell = (Graphics2D) canvas.create();
        try {
            cell.clipRect(0, 0, CELL_WIDTH, CELL_HEIGHT);
            // 카메라가 오른쪽으로 가면 객차는 왼쪽으로 밀려 보이므로 반대 방향으로 옮긴다.
            // 이후에는 layout.json의 좌표(객차 픽셀)를 그대로 넣어 그린다.
            cell.translate(-TrainCamera.leftXFollowing(player.x()), 0);
            cell.drawImage(trainAssets.carriage(), 0, 0, null);
            drawPassengers(cell, passengers);
            drawPlayer(cell, player);
        } finally {
            cell.dispose();
        }
    }

    // 발 y가 작을수록 안쪽이라 먼저 그려야 앞 승객에게 가려진다.
    private void drawPassengers(Graphics2D cell, List<Passenger> passengers) {
        List<Passenger> passengersByDepth = passengers.stream()
                .sorted(Comparator.comparingDouble(passenger -> passenger.foot().y()))
                .toList();
        for (Passenger passenger : passengersByDepth) {
            double spriteLeft = passenger.foot().x() - SPRITE_SIZE / 2.0;
            double spriteTop = passenger.foot().y() - SPRITE_SIZE;
            BufferedImage sprite = trainAssets.passengerIdle(passenger.appearance(), passenger.facingDirection());
            drawAt(cell, sprite, spriteLeft, spriteTop, SPRITE_SIZE);
        }
    }

    // 위치는 발밑 가운데라 그림 왼쪽 위는 (발X - 반 폭, 발Y - 높이)다.
    private void drawPlayer(Graphics2D cell, TrainPlayer player) {
        double spriteLeft = player.x() - SPRITE_SIZE / 2.0;
        double spriteTop = player.y() - SPRITE_SIZE;
        boolean facingLeft = player.direction() == Direction.LEFT;
        drawFootCircle(cell, player, facingLeft);
        BufferedImage sprite = player.walking() ? runFrame(facingLeft) : idleFrame(facingLeft);
        drawAt(cell, sprite, spriteLeft, spriteTop, SPRITE_SIZE);
    }

    // 걷는 그림은 발이 뛰어올라도 원은 바닥에 둔다.
    private static void drawFootCircle(Graphics2D cell, TrainPlayer player, boolean facingLeft) {
        double centerOffsetX = facingLeft ? -FOOT_CIRCLE_CENTER_OFFSET_X : FOOT_CIRCLE_CENTER_OFFSET_X;
        double centerX = player.x() + centerOffsetX;
        double centerY = player.y() - FOOT_CIRCLE_CENTER_RISE;
        double circleLeft = centerX - FOOT_CIRCLE_WIDTH / 2;
        double circleTop = centerY - FOOT_CIRCLE_HEIGHT / 2;
        Ellipse2D footCircle = new Ellipse2D.Double(circleLeft, circleTop, FOOT_CIRCLE_WIDTH, FOOT_CIRCLE_HEIGHT);
        Graphics2D circle = (Graphics2D) cell.create();
        try {
            circle.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            circle.setColor(FOOT_CIRCLE_FILL);
            circle.fill(footCircle);
            circle.setColor(FOOT_CIRCLE_LINE);
            circle.setStroke(FOOT_CIRCLE_STROKE);
            circle.draw(footCircle);
        } finally {
            circle.dispose();
        }
    }

    private BufferedImage idleFrame(boolean facingLeft) {
        return facingLeft ? trainAssets.playerIdleLeft() : trainAssets.playerIdleRight();
    }

    private BufferedImage runFrame(boolean facingLeft) {
        List<BufferedImage> frames = facingLeft ? trainAssets.playerRunLeft() : trainAssets.playerRunRight();
        return frames.get((int) ((System.nanoTime() / RUN_FRAME_NANOS) % frames.size()));
    }

    // drawImage(int, int)는 좌표를 정수로 잘라 걸을 때 흔들려서, 실수 위치를 변환 행렬로 넘긴다.
    private static void drawAt(Graphics2D cell, BufferedImage image, double left, double top, double size) {
        AffineTransform transform = AffineTransform.getTranslateInstance(left, top);
        transform.scale(size / image.getWidth(), size / image.getHeight());
        cell.drawImage(image, transform, null);
    }
}
