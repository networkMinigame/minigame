package networkgame.client.screen.train.view;

import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.*;
import networkgame.client.screen.train.model.TrainPlayer;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.protocol.PassengerState;

/** 열차 승객 세기 화면. 2×2 칸마다 참가자 한 명의 객차를 그 참가자를 따라가며 그린다. 빈 칸은 배경색으로 둔다. */
public final class TrainView extends JPanel {

    // 출처: resources/train/layout.json의 camera. 한 칸에 보이는 객차 영역이다.
    private static final int CELL_WIDTH = TrainCamera.VIEW_WIDTH;
    private static final int CELL_HEIGHT = TrainCamera.VIEW_HEIGHT;
    private static final int GRID_COLUMNS = 2;
    private static final int GRID_ROWS = 2;
    private static final int GRID_WIDTH = CELL_WIDTH * GRID_COLUMNS;
    private static final int GRID_HEIGHT = CELL_HEIGHT * GRID_ROWS;

    private final Map<Integer, CarriageLayer> carriageLayers = new HashMap<>();
    private final TrainAssets trainAssets;
    private final TrainPlayerRenderer playerRenderer;
    private final TrainCounterRenderer counterRenderer;
    private final int localPlayerId;
    private final Supplier<List<TrainPlayer>> trainPlayerSupplier;
    private final IntFunction<List<PassengerState>> passengerLookup;
    private final IntSupplier localCountSupplier;
    private final IntSupplier remainingSecondsSupplier;

    public TrainView(
            TrainAssets trainAssets,
            CatSpriteLookup catSpriteLookup,
            int localPlayerId,
            Supplier<List<TrainPlayer>> trainPlayerSupplier,
            IntFunction<List<PassengerState>> passengerLookup,
            IntSupplier localCountSupplier,
            IntSupplier remainingSecondsSupplier) {
        this.trainAssets = trainAssets;
        this.playerRenderer = new TrainPlayerRenderer(catSpriteLookup);
        this.counterRenderer = new TrainCounterRenderer(trainAssets.counterUpImage(), trainAssets.counterDownImage());
        this.localPlayerId = localPlayerId;
        this.trainPlayerSupplier = trainPlayerSupplier;
        this.passengerLookup = passengerLookup;
        this.localCountSupplier = localCountSupplier;
        this.remainingSecondsSupplier = remainingSecondsSupplier;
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
            List<TrainPlayer> players = trainPlayerSupplier.get();
            removeCarriagesOfDepartedPlayers(players);
            for (TrainPlayer player : players) {
                drawPlayerCell(canvas, player);
            }
            if (!players.isEmpty()) {
                TrainTimerRenderer.draw(canvas, getFont(), GRID_WIDTH / 2, remainingSecondsSupplier.getAsInt());
            }
        } finally {
            canvas.dispose();
        }
    }

    private void removeCarriagesOfDepartedPlayers(List<TrainPlayer> players) {
        if (carriageLayers.size() <= players.size()) return;
        carriageLayers.keySet().removeIf(id -> hasLeft(id, players));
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
                counterRenderer.draw(cell, getFont(), localCountSupplier.getAsInt());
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
            playerRenderer.draw(scene, player, isLocalPlayer(player));
        } finally {
            scene.dispose();
        }
    }

    private CarriageLayer prepareCarriage(int playerId, Graphics2D cell, double cameraX) {
        CarriageLayer layer = carriageLayers.computeIfAbsent(playerId, id -> new CarriageLayer(trainAssets));
        layer.updatePassengerLayoutIfChanged(passengerLookup.apply(playerId));
        layer.prepareBackgroundCache(cell, cameraX, System.nanoTime());
        return layer;
    }

    private boolean isLocalPlayer(TrainPlayer player) {
        return player.playerId() == localPlayerId;
    }
}
