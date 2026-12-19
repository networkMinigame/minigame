package networkgame.client.screen.dodge.view;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import networkgame.client.screen.dodge.view.assets.DogSprites;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;

final class DogWaveRenderer {
    private static final double DOG_SIZE_CELLS = 0.82;
    private static final double WAITING_GAP_CELLS = 0.05;
    private static final double TOP_OVERLAP_CELLS = 0.06;
    private static final int FRAMES_PER_CELL = 3;

    private DogWaveRenderer() {}

    static void draw(Graphics2D canvas, DodgeViewport viewport, DogSprites sprites, List<DogState> dogs) {
        for (DogState dog : dogs) {
            if (!sprites.supports(dog.direction())) continue;
            drawDog(canvas, viewport, sprites, dog);
        }
    }

    private static void drawDog(Graphics2D canvas, DodgeViewport viewport, DogSprites sprites, DogState dog) {
        BufferedImage image = dogImage(sprites, dog);
        int size = dogSizePixels(viewport, dog);
        double offset = waitingOffsetPixels(viewport, dog, size);
        int spriteLeft = spriteLeftPixels(viewport, dog, offset, size);
        int spriteTop = spriteTopPixels(viewport, dog, offset, size);
        canvas.drawImage(image, spriteLeft, spriteTop, size, size, null);
    }

    private static int spriteLeftPixels(DodgeViewport viewport, DogState dog, double offset, int size) {
        double centerX = viewport.toScreenX(dog.x()) - dog.direction().dx() * offset;
        return (int) Math.round(centerX - size / 2.0);
    }

    private static int spriteTopPixels(DodgeViewport viewport, DogState dog, double offset, int size) {
        double centerY = viewport.toScreenY(dog.y()) - dog.direction().dy() * offset;
        return (int) Math.round(centerY - size / 2.0);
    }

    private static double waitingOffsetPixels(DodgeViewport viewport, DogState dog, int size) {
        if (dog.phase() != DogState.Phase.WARNING) return 0;
        // 출발선에서 돌진 반대 방향으로 옮기되 위쪽 강아지의 발끝은 선에 걸친다.
        double gapCells = dog.direction() == Direction.DOWN ? -TOP_OVERLAP_CELLS : WAITING_GAP_CELLS;
        double halfSize = size / 2.0;
        double gapPixels = viewport.cellSize() * gapCells;
        return halfSize + gapPixels;
    }

    private static int dogSizePixels(DodgeViewport viewport, DogState dog) {
        int size = (int) Math.round(viewport.cellSize() * DOG_SIZE_CELLS);
        if (dog.phase() == DogState.Phase.WARNING) {
            // 경기장이 화면 중앙에 있으므로 양쪽 여백의 폭은 같다.
            double margin = dog.direction().dx() == 0 ? viewport.arenaY() : viewport.arenaX();
            int available = (int) Math.floor(margin - viewport.cellSize() * WAITING_GAP_CELLS);
            size = Math.min(size, available);
        }
        return Math.max(1, size);
    }

    private static BufferedImage dogImage(DogSprites sprites, DogState dog) {
        return switch (dog.phase()) {
            case WARNING -> sprites.ready(dog.direction());
            case CHARGING -> sprites.runFrame(dog.direction(), runFrameIndex(dog));
        };
    }

    // 같은 서버 좌표를 다시 그려도 프레임이 바뀌지 않는다.
    private static long runFrameIndex(DogState dog) {
        double distance = switch (dog.direction()) {
            case RIGHT -> dog.x();
            case LEFT -> DodgeArena.GRID_SIZE - dog.x();
            case DOWN -> dog.y();
            case UP -> DodgeArena.GRID_SIZE - dog.y();
        };
        return (long) (distance * FRAMES_PER_CELL);
    }
}
