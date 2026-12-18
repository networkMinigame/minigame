package networkgame.client.minigame.train.view;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import networkgame.client.assets.ButtonImages;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.client.view.ImageButtons;
import networkgame.game.train.Passenger;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerState;

/** 열차 승객 세기 화면. 2×2로 나눠 왼쪽 위 칸에 1P 시점을 그리고, 나머지는 배경색으로 둔다. */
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
    private static final int BAG_SIZE = 88;
    private static final int BAG_OFFSET_X_FACING_RIGHT = -7;
    private static final int BAG_OFFSET_X_FACING_LEFT = 64;
    private static final int BAG_OFFSET_Y = 51;
    // 로비와 같은 빠르기다. 로비는 16ms 프레임 3번마다 걷기 그림을 넘긴다.
    private static final long RUN_FRAME_NANOS = 48_000_000;

    private final TrainAssets trainAssets;
    private final Supplier<GamePlayerState> firstPlayerState;
    private final Supplier<List<Passenger>> firstPlayerPassengers;
    private double lastPaintedPlayerX = Double.NaN;

    public TrainView(
            TrainAssets trainAssets,
            ButtonImages quitButtonImages,
            Runnable onQuitClicked,
            Supplier<GamePlayerState> firstPlayerState,
            Supplier<List<Passenger>> firstPlayerPassengers) {
        this.trainAssets = trainAssets;
        this.firstPlayerState = firstPlayerState;
        this.firstPlayerPassengers = firstPlayerPassengers;
        // PR #86 로딩 화면과 같은 색이라 넘어올 때 남는 영역 색이 바뀌지 않는다.
        setBackground(Color.BLACK);
        // 그림은 paintComponent가 그리고, 레이아웃은 버튼을 오른쪽 위에 얹는 데만 쓴다.
        setLayout(new FlowLayout(FlowLayout.RIGHT));
        add(ImageButtons.create(quitButtonImages, onQuitClicked));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            fitGridToPanel(canvas);
            drawFirstPlayerCell(canvas, firstPlayerState.get(), firstPlayerPassengers.get());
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
    private void drawFirstPlayerCell(Graphics2D canvas, GamePlayerState player, List<Passenger> passengers) {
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
    // 가방은 등 뒤에 오므로 먼저 그린다. 가방 오프셋은 발이 아니라 스프라이트 왼쪽 위 기준이다.
    private void drawPlayer(Graphics2D cell, GamePlayerState player) {
        double spriteLeft = player.x() - SPRITE_SIZE / 2.0;
        double spriteTop = player.y() - SPRITE_SIZE;
        boolean facingLeft = player.direction() == Direction.LEFT;
        boolean walking = player.x() != lastPaintedPlayerX;
        lastPaintedPlayerX = player.x();

        int bagOffsetX = facingLeft ? BAG_OFFSET_X_FACING_LEFT : BAG_OFFSET_X_FACING_RIGHT;
        drawAt(cell, trainAssets.bag(), spriteLeft + bagOffsetX, spriteTop + BAG_OFFSET_Y, BAG_SIZE);
        BufferedImage sprite = walking ? runFrame(facingLeft) : idleFrame(facingLeft);
        drawAt(cell, sprite, spriteLeft, spriteTop, SPRITE_SIZE);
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
