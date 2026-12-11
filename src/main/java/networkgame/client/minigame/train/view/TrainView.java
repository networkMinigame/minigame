package networkgame.client.minigame.train.view;

import java.awt.*;
import javax.swing.*;
import networkgame.client.minigame.train.view.assets.TrainAssets;

/** 열차 승객 세기 화면. 2x2로 나눠 왼쪽 위 칸에 1P 시점을 그리고, 나머지는 배경색으로 둡니다 */
public final class TrainView extends JPanel {

    // 출처: resources/train/layout.json의 camera. 한 칸에 보이는 객차 영역이다.
    private static final int CELL_WIDTH = 1280;
    private static final int CELL_HEIGHT = 720;
    // 입장 직후라 카메라가 객차 왼쪽 끝(입구)에 있다.
    private static final int ENTRANCE_CAMERA_X = 0;

    private final TrainAssets trainAssets;

    public TrainView(TrainAssets trainAssets) {
        this.trainAssets = trainAssets;
        // PR #86 로딩 화면과 같은 색이라 넘어올 때 남는 영역 색이 바뀌지 않는다.
        setBackground(Color.BLACK);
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

    // 이후 좌표를 칸 픽셀 그대로쓰도록, 2x2 전체가 비율을 유지합니다.
    private void fitGridToPanel(Graphics2D canvas) {

        // 가상 그림판 크기
        int gridWidth = CELL_WIDTH * 2;
        int gridHeight = CELL_HEIGHT * 2;
        // 배율: 둘 중 작은 쪽 (16:9) 비율 유지
        double gridToPanelScale = Math.min((double) getWidth() / gridWidth, (double) getHeight() / gridHeight);

        // 가운데로 옮김
        double marginX = (getWidth() - gridWidth * gridToPanelScale) / 2;
        double marginY = (getHeight() - gridHeight * gridToPanelScale) / 2;
        canvas.translate(marginX, marginY);
        // 좌표를 가상 픽셀로
        canvas.scale(gridToPanelScale, gridToPanelScale);
        // 그림을 줄이거나 늘릴때 계단 현상 대신 부드럽게 보간합니다.
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    // 객차가 밖으로 넘치지 않게 자르고, 카메라 위치만큼 객차를 왼쪽으로 밉니다.
    private void drawFirstPlayerCell(Graphics2D canvas) {
        Graphics2D cell = (Graphics2D) canvas.create();

        try {
            cell.clipRect(0, 0, CELL_WIDTH, CELL_HEIGHT);
            cell.translate(-ENTRANCE_CAMERA_X, 0);
            cell.drawImage(trainAssets.carriage(), 0, 0, null);
        } finally {
            cell.dispose();
        }
    }
}
