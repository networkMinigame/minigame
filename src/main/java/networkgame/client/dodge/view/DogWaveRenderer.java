package networkgame.client.dodge.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import networkgame.client.dodge.view.assets.DogSprites;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;

final class DogWaveRenderer {
    private static final Color DANGER = new Color(220, 42, 32, 95);
    private static final Color CHEVRON = new Color(255, 245, 180, 220);
    private static final double DOG_SIZE_CELLS = 0.82;
    private static final double WAITING_GAP_CELLS = 0.05;
    private static final double TOP_OVERLAP_CELLS = 0.06;
    private static final int FRAMES_PER_CELL = 3;

    private static final double ARROW_BACK = 0.45;
    private static final double ARROW_TIP = 0.58;
    private static final double ARROW_HALF_HEIGHT = 0.13;
    private static final float STROKE_WIDTH = 0.06f;
    private static final BasicStroke ARROW_STROKE =
            new BasicStroke(STROKE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final Path2D ARROWS = createArrows();

    private DogWaveRenderer() {}

    static void draw(Graphics2D canvas, DodgeViewport viewport, DogSprites sprites, List<DogState> dogs) {
        List<DogState> drawableDogs =
                dogs.stream().filter(dog -> sprites.supports(dog.direction())).toList();
        // 겹치는 웨이브의 예고 띠가 돌진 중인 강아지를 덮지 않도록 먼저 그린다.
        for (DogState dog : drawableDogs) {
            if (dog.phase() != DogState.Phase.WARNING) continue;
            drawWarningLane(canvas, viewport, dog);
        }
        for (DogState dog : drawableDogs) {
            drawDog(canvas, viewport, sprites, dog);
        }
    }

    private static void drawWarningLane(Graphics2D canvas, DodgeViewport viewport, DogState dog) {
        Graphics2D lane = (Graphics2D) canvas.create();
        try {
            faceChargeDirection(lane, viewport, dog);
            fillWarningLane(lane);
            drawArrows(lane);
        } finally {
            lane.dispose();
        }
    }

    private static Point2D laneStart(DogState dog) {
        double center = dog.lane() + 0.5;
        return dog.direction() == Direction.DOWN
                ? new Point2D.Double(center, dog.y())
                : new Point2D.Double(dog.x(), center);
    }

    private static void faceChargeDirection(Graphics2D lane, DodgeViewport viewport, DogState dog) {
        Point2D start = laneStart(dog);
        lane.translate(viewport.toScreenX(start.getX()), viewport.toScreenY(start.getY()));
        lane.scale(viewport.cellSize(), viewport.cellSize());
        lane.rotate(Math.atan2(dog.direction().dy(), dog.direction().dx()));
    }

    private static void fillWarningLane(Graphics2D lane) {
        lane.setColor(DANGER);
        lane.fill(new Rectangle2D.Double(0, -0.5, DodgeArena.GRID_SIZE, 1));
    }

    private static void drawArrows(Graphics2D lane) {
        lane.setColor(CHEVRON);
        lane.setStroke(ARROW_STROKE);
        lane.draw(ARROWS);
    }

    private static Path2D createArrows() {
        Path2D arrows = new Path2D.Double();
        for (int cell = 0; cell < DodgeArena.GRID_SIZE; cell++) {
            arrows.moveTo(cell + ARROW_BACK, -ARROW_HALF_HEIGHT);
            arrows.lineTo(cell + ARROW_TIP, 0);
            arrows.lineTo(cell + ARROW_BACK, ARROW_HALF_HEIGHT);
        }
        return arrows;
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
