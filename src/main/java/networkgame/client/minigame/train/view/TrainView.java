package networkgame.client.minigame.train.view;

import java.awt.*;
import javax.swing.*;
import networkgame.client.assets.ButtonImages;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.client.view.ImageButtons;

/** 열차 승객 세기 화면. 2×2로 나눠 왼쪽 위 칸에 1P 시점을 그리고, 나머지는 배경색으로 둔다. */
public final class TrainView extends JPanel {

    // 출처: resources/train/layout.json의 camera. 한 칸에 보이는 객차 영역이다.
    private static final int CELL_WIDTH = 1280;
    private static final int CELL_HEIGHT = 720;
    private static final int GRID_COLUMNS = 2;
    private static final int GRID_ROWS = 2;
    private static final int GRID_WIDTH = CELL_WIDTH * GRID_COLUMNS;
    private static final int GRID_HEIGHT = CELL_HEIGHT * GRID_ROWS;
    // 출처: resources/train/layout.json의 player. 객차 픽셀 기준이다.
    private static final int SPRITE_SIZE = 147;
    private static final int ENTRY_FOOT_X = 91;
    private static final int ENTRY_FOOT_Y = 676;
    private static final int BAG_SIZE = 88;
    private static final int BAG_OFFSET_X_FACING_RIGHT = -7;
    private static final int BAG_OFFSET_Y = 51;
    // 입장 직후라 카메라가 객차 왼쪽 끝(입구)에 있다.
    private static final int ENTRANCE_CAMERA_X = 0;

    private final TrainAssets trainAssets;

    public TrainView(TrainAssets trainAssets, ButtonImages quitButtonImages, Runnable onQuitClicked) {
        this.trainAssets = trainAssets;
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
            drawFirstPlayerCell(canvas);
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
    private void drawFirstPlayerCell(Graphics2D canvas) {
        Graphics2D cell = (Graphics2D) canvas.create();
        try {
            cell.clipRect(0, 0, CELL_WIDTH, CELL_HEIGHT);
            // 카메라가 오른쪽으로 가면 객차는 왼쪽으로 밀려 보이므로 반대 방향으로 옮긴다.
            // 이후에는 layout.json의 좌표(객차 픽셀)를 그대로 넣어 그린다.
            cell.translate(-ENTRANCE_CAMERA_X, 0);
            cell.drawImage(trainAssets.carriage(), 0, 0, null);
            drawEnteringPlayer(cell);
        } finally {
            cell.dispose();
        }
    }

    // 입장 위치는 발밑 가운데라 그림 왼쪽 위는 (발X - 반 폭, 발Y - 높이)다.
    // 오른쪽을 보면 가방이 등 뒤에 오므로 가방을 먼저 그린다.
    private void drawEnteringPlayer(Graphics2D cell) {
        int spriteLeft = ENTRY_FOOT_X - SPRITE_SIZE / 2;
        int spriteTop = ENTRY_FOOT_Y - SPRITE_SIZE;

        drawBagFacingRight(cell, spriteLeft, spriteTop);
        cell.drawImage(trainAssets.player(), spriteLeft, spriteTop, SPRITE_SIZE, SPRITE_SIZE, null);
    }

    // 가방 오프셋은 발이 아니라 스프라이트 왼쪽 위 기준이다.
    private void drawBagFacingRight(Graphics2D cell, int spriteLeft, int spriteTop) {
        int bagLeft = spriteLeft + BAG_OFFSET_X_FACING_RIGHT;
        int bagTop = spriteTop + BAG_OFFSET_Y;
        cell.drawImage(trainAssets.bag(), bagLeft, bagTop, BAG_SIZE, BAG_SIZE, null);
    }
}
