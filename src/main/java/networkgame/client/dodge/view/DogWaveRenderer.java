package networkgame.client.dodge.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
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
    private static final int FRAMES_PER_CELL = 3;

    private DogWaveRenderer() {}

    static void draw(Graphics2D canvas, DodgeViewport viewport, DogSprites sprites, List<DogState> dogs) {
        // 겹치는 웨이브의 예고 띠가 이미 돌진 중인 강아지를 덮지 않게 한다.
        for (DogState dog : dogs) {
            if (dog.phase() == DogState.Phase.WARNING && sprites.supports(dog.direction())) {
                drawWarningLane(canvas, viewport, dog);
            }
        }
        for (DogState dog : dogs) {
            if (sprites.supports(dog.direction())) {
                drawDog(canvas, viewport, sprites, dog);
            }
        }
    }

    private static void drawWarningLane(Graphics2D canvas, DodgeViewport viewport, DogState dog) {
        Graphics2D lane = (Graphics2D) canvas.create();
        try {
            Direction direction = dog.direction();
            double center = dog.lane() + 0.5;
            boolean vertical = direction == Direction.DOWN;
            double startX = vertical ? center : dog.x();
            double startY = vertical ? dog.y() : center;
            lane.translate(viewport.toScreenX(startX), viewport.toScreenY(startY));
            lane.scale(viewport.cellSize(), viewport.cellSize());
            // 출발선에서 돌진 방향을 바라보는 좌표계로 바꿔 가로·세로 모두 한 칸 폭으로 그린다.
            lane.rotate(Math.atan2(direction.dy(), direction.dx()));
            lane.setColor(DANGER);
            lane.fill(new Rectangle2D.Double(0, -0.5, DodgeArena.GRID_SIZE, 1));
            lane.setColor(CHEVRON);
            lane.setStroke(new BasicStroke(0.06f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D arrows = new Path2D.Double();
            for (int cell = 0; cell < DodgeArena.GRID_SIZE; cell++) {
                arrows.moveTo(cell + 0.45, -0.13);
                arrows.lineTo(cell + 0.58, 0);
                arrows.lineTo(cell + 0.45, 0.13);
            }
            lane.draw(arrows);
        } finally {
            lane.dispose();
        }
    }

    private static void drawDog(Graphics2D canvas, DodgeViewport viewport, DogSprites sprites, DogState dog) {
        BufferedImage image = switch (dog.phase()) {
            case WARNING -> sprites.ready(dog.direction());
            case CHARGING -> sprites.runFrame(dog.direction(), runFrameIndex(dog));
        };
        int size = Math.max(1, (int) Math.round(viewport.cellSize() * DOG_SIZE_CELLS));
        int x = (int) Math.round(viewport.toScreenX(dog.x()) - size / 2.0);
        int y = (int) Math.round(viewport.toScreenY(dog.y()) - size / 2.0);
        canvas.drawImage(image, x, y, size, size, null);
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
