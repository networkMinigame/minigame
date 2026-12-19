package networkgame.client.screen.dodge.view.assets;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import networkgame.client.screen.dodge.controller.DodgeController;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DogWaveRenderingTest {
    private static final Map<Direction, Color> RUN_COLORS =
            Map.of(Direction.RIGHT, Color.BLUE, Direction.LEFT, Color.GREEN, Direction.DOWN, Color.MAGENTA);

    @Test
    @DisplayName("지원하지 않는 위쪽 예고를 건너뛰고 함께 받은 돌진은 그린다")
    void skipsUnsupportedWarning() throws Exception {
        // given
        BufferedImage output = image(500, 500);
        BufferedImage empty = image(500, 500);
        ServerMsg.DogWaveState wave = new ServerMsg.DogWaveState(List.of(
                new DogState(1, Direction.UP, 1, DogState.Phase.WARNING, 1.5, 5),
                new DogState(2, Direction.RIGHT, 2, DogState.Phase.CHARGING, 2, 2.5)));

        // when
        SwingUtilities.invokeAndWait(() -> {
            DodgeController dodgeController = startGame();
            paint(dodgeController, empty);
            dodgeController.handleServerMessage(wave);
            paint(dodgeController, output);
        });

        // then
        assertThat(pixel(output, 1.5, 5)).isEqualTo(pixel(empty, 1.5, 5));
        assertThat(pixel(output, 2, 2.5)).isEqualTo(Color.BLUE.getRGB());
    }

    @ParameterizedTest
    @CsvSource({"RIGHT, 1000, 600, 0, 1.5, 2, 1.5", "LEFT, 600, 900, 5, 1.5, 3, 1.5", "DOWN, 1500, 500, 1.5, 0, 1.5, 2"
    })
    @DisplayName("대기 중에는 바닥 표시 없이 강아지만 그리며 돌진하면 서버 좌표에 표시한다")
    void drawsWaitingDogWithoutLaneMarkersThenCharges(
            Direction direction, int width, int height, double startX, double startY, double x, double y)
            throws Exception {
        // given
        DogState ready = new DogState(1, direction, 1, DogState.Phase.WARNING, startX, startY);
        DogState running = new DogState(1, direction, 1, DogState.Phase.CHARGING, x, y);
        BufferedImage warning = image(width, height);
        BufferedImage empty = image(width, height);
        BufferedImage charge = image(width, height);

        // when
        SwingUtilities.invokeAndWait(() -> {
            DodgeController dodgeController = startGame();
            paint(dodgeController, empty);
            dodgeController.handleServerMessage(new ServerMsg.DogWaveState(List.of(ready)));
            paint(dodgeController, warning);
            dodgeController.handleServerMessage(new ServerMsg.DogWaveState(List.of(running)));
            paint(dodgeController, charge);
        });

        // then
        double waitingX = startX - direction.dx() * 0.35;
        double waitingY = startY - direction.dy() * 0.35;
        assertThat(pixel(warning, waitingX, waitingY)).isEqualTo(Color.YELLOW.getRGB());
        if (direction == Direction.DOWN) {
            assertThat(pixel(warning, startX, startY)).isEqualTo(Color.YELLOW.getRGB());
            assertThat(pixel(warning, startX, startY + 0.1)).isNotEqualTo(Color.YELLOW.getRGB());
        } else {
            assertThat(pixel(warning, startX, startY)).isNotEqualTo(Color.YELLOW.getRGB());
        }
        assertThat(arenaInterior(warning)).isEqualTo(arenaInterior(empty));
        assertThat(pixel(charge, x, y)).isEqualTo(RUN_COLORS.get(direction).getRGB());
        assertThat(pixel(charge, startX, startY)).isEqualTo(pixel(empty, startX, startY));
        assertThat(pixel(charge, waitingX, waitingY)).isEqualTo(pixel(empty, waitingX, waitingY));
    }

    @Test
    @DisplayName("이전 경기의 예고와 돌진이 새 경기 화면에 남지 않는다")
    void startsNewScreenWithoutOldWaves() throws Exception {
        // given
        BufferedImage before = image(800, 800);
        BufferedImage empty = image(800, 800);
        BufferedImage after = image(800, 800);
        ServerMsg.DogWaveState wave = new ServerMsg.DogWaveState(List.of(
                new DogState(1, Direction.RIGHT, 1, DogState.Phase.CHARGING, 2, 1.5),
                new DogState(2, Direction.DOWN, 2, DogState.Phase.WARNING, 2.5, 0)));

        // when
        SwingUtilities.invokeAndWait(() -> {
            DodgeController first = startGame();
            paint(first, empty);
            first.handleServerMessage(wave);
            paint(first, before);
            first.deactivate();
            paint(startGame(), after);
        });

        // then
        assertThat(pixel(before, 2, 1.5)).isEqualTo(Color.BLUE.getRGB());
        assertThat(pixel(before, 2.5, -0.35)).isEqualTo(Color.YELLOW.getRGB());
        assertThat(pixel(before, 2.5, 3.5)).isEqualTo(pixel(empty, 2.5, 3.5));
        assertThat(pixel(after, 2, 1.5)).isEqualTo(pixel(empty, 2, 1.5));
        assertThat(pixel(after, 2.5, -0.35)).isEqualTo(pixel(empty, 2.5, -0.35));
    }

    // 출발선에 걸치는 강아지 발끝을 제외하고 격자 안쪽을 빈 경기장과 비교한다.
    private static int[] arenaInterior(BufferedImage frame) {
        int side = (int) Math.round(Math.min(frame.getWidth(), frame.getHeight()) * 0.8);
        int inset = (int) Math.ceil(side / 5.0 * 0.1);
        int left = (frame.getWidth() - side) / 2 + inset;
        int top = (frame.getHeight() - side) / 2 + inset;
        int size = side - 2 * inset;
        return frame.getRGB(left, top, size, size, null, 0, size);
    }

    // 정사각형 배경의 중앙 80%가 5칸이다. 실제 변환 코드와 독립적으로 기대 위치를 계산한다.
    private static int pixel(BufferedImage output, double x, double y) {
        double cell = Math.min(output.getWidth(), output.getHeight()) * 0.8 / 5;
        return output.getRGB((int) Math.round(output.getWidth() / 2.0 + (x - 2.5) * cell), (int)
                Math.round(output.getHeight() / 2.0 + (y - 2.5) * cell));
    }

    private static DodgeController startGame() {
        Map<Direction, BufferedImage> ready = new EnumMap<>(Direction.class);
        Map<Direction, List<BufferedImage>> run = new EnumMap<>(Direction.class);
        RUN_COLORS.forEach((direction, color) -> {
            ready.put(direction, sprite(Color.YELLOW));
            run.put(direction, List.of(sprite(color)));
        });
        DodgeAssets assets =
                new DodgeAssets(sprite(Color.BLACK), new DogSprites(ready, run), List.of(), sprite(Color.GRAY));
        DodgeController dodgeController =
                new DodgeController(assets, (character, direction) -> sprite(Color.WHITE), ignored -> {});
        dodgeController.handleServerMessage(new ServerMsg.Start(List.of()));
        return dodgeController;
    }

    private static BufferedImage sprite(Color color) {
        BufferedImage sprite = image(1, 1);
        sprite.setRGB(0, 0, color.getRGB());
        return sprite;
    }

    private static BufferedImage image(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    private static void paint(DodgeController dodgeController, BufferedImage output) {
        dodgeController.view().setSize(output.getWidth(), output.getHeight());
        Graphics2D graphics = output.createGraphics();
        try {
            dodgeController.view().paint(graphics);
        } finally {
            graphics.dispose();
        }
    }
}
