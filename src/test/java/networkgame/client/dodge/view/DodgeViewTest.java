package networkgame.client.dodge.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import networkgame.client.dodge.model.DodgePlayer;
import networkgame.client.dodge.model.DodgeState;
import networkgame.client.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.client.dodge.view.assets.DogSprites;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DodgeViewTest {
    private static DogSprites dogs;

    @Test
    @DisplayName("서버 무적 상태에 따라 해당 고양이의 넘어짐과 원래 모습을 번갈아 그린다")
    void rendersStunnedCatUntilRecovery() throws Exception {
        // given
        BufferedImage output = image(1000, 600, Color.BLACK);
        DodgeAssets sprites = new DodgeAssets(
                image(1000, 600, Color.BLACK), dogs, List.of(image(10, 10, Color.BLUE), image(10, 10, Color.RED)));
        SwingUtilities.invokeAndWait(() -> {
            DodgeState state = new DodgeState();
            state.start(List.of(new GamePlayerInfo(3, "cat", 1, 1.5, 1.5)));
            DodgeView view = new DodgeView(
                    state::players, List::of, sprites, (character, direction) -> image(10, 10, Color.GREEN));
            // when
            state.applyMovement(List.of(new GamePlayerState(3, 1.5, 1.5, Direction.DOWN, 2, true)));
            paint(view, output);
            // then
            assertThat(output.getRGB(404, 204)).isEqualTo(Color.RED.getRGB());
            state.applyMovement(List.of(new GamePlayerState(3, 1.5, 1.5, Direction.DOWN, 2, false)));
            paint(view, output);
            assertThat(output.getRGB(404, 204)).isEqualTo(Color.GREEN.getRGB());
        });
    }

    @BeforeAll
    static void loadDogs() throws Exception {
        dogs = DodgeAssetLoader.load(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB))
                .dogs();
    }

    private static DodgeAssets assets(BufferedImage background) {
        return new DodgeAssets(background, dogs, List.of());
    }

    @ParameterizedTest
    @CsvSource({"1000, 600, 260, 60", "600, 1000, 60, 260"})
    @DisplayName("가로·세로 창에서 경기장 안에만 5×5 격자를 그린다")
    void drawsGridInsideArena(int width, int height, int left, int top) throws Exception {
        // given
        BufferedImage output = image(width, height, Color.BLACK);
        DodgeAssets background = assets(image(600, 600, Color.BLACK));

        // when
        SwingUtilities.invokeAndWait(
                () -> paint(new DodgeView(List::of, List::of, background, (character, direction) -> null), output));

        // then
        // 600px 배경의 중앙 480px을 5칸으로 나누면 한 칸은 96px이다.
        int black = Color.BLACK.getRGB();
        for (int i = 0; i < 5; i++) {
            int x = left + i * 96;
            int y = top + i * 96;
            for (int j = 0; j < 5; j++) {
                int centerX = left + j * 96 + 48;
                int centerY = top + j * 96 + 48;
                assertThat(output.getRGB(x, centerY)).isNotEqualTo(black);
                assertThat(output.getRGB(centerX, y)).isNotEqualTo(black);
                assertThat(output.getRGB(x + 48, centerY)).isEqualTo(black);
            }
            assertThat(output.getRGB(left + 479, y + 48)).isNotEqualTo(black);
            assertThat(output.getRGB(x + 48, top + 479)).isNotEqualTo(black);
            assertThat(output.getRGB(left - 1, y + 48)).isEqualTo(black);
            assertThat(output.getRGB(left + 480, y + 48)).isEqualTo(black);
            assertThat(output.getRGB(x + 48, top - 1)).isEqualTo(black);
            assertThat(output.getRGB(x + 48, top + 480)).isEqualTo(black);
        }
    }

    @Test
    @DisplayName("실제 참가자의 색상 번호와 시작 좌표로 고양이를 그린다")
    void drawsServerAssignedPlayers() throws Exception {
        // given
        List<DodgePlayer> players = List.of(
                new DodgePlayer(3, "Dong9", 2, 1.5, 1.5, Direction.DOWN),
                new DodgePlayer(1, "박지호", 0, 3.5, 3.5, Direction.DOWN));
        BufferedImage output = image(1000, 600, Color.BLACK);
        List<Integer> drawnCharacters = new ArrayList<>();

        // when
        SwingUtilities.invokeAndWait(() -> {
            DodgeView view = new DodgeView(
                    () -> players, List::of, assets(image(1000, 600, Color.BLACK)), (character, direction) -> {
                        drawnCharacters.add(character);
                        return image(10, 10, character == 2 ? Color.RED : Color.BLUE);
                    });
            paint(view, output);
        });

        // then
        assertThat(drawnCharacters).containsExactly(2, 0);
        assertThat(output.getRGB(404, 204)).isEqualTo(Color.RED.getRGB());
        assertThat(output.getRGB(596, 396)).isEqualTo(Color.BLUE.getRGB());
    }

    @ParameterizedTest
    @CsvSource({"1000, 650", "650, 950", "1500, 500"})
    @DisplayName("창 크기가 달라도 논리 좌표를 변환한 위치에 고양이를 그린다")
    void drawsAtConvertedPosition(int width, int height) throws Exception {
        // given
        DodgePlayer player = new DodgePlayer(3, "Dong9", 2, 1.5, 1.5, Direction.DOWN);
        DodgeViewport viewport = DodgeViewport.fitToWindow(width, height, 1000, 600);
        BufferedImage output = image(width, height, Color.BLACK);

        // when
        SwingUtilities.invokeAndWait(() -> {
            DodgeView view = new DodgeView(
                    () -> List.of(player),
                    List::of,
                    assets(image(1000, 600, Color.BLACK)),
                    (character, direction) -> image(10, 10, Color.RED));
            paint(view, output);
        });

        // then
        int screenX = (int) Math.round(viewport.toScreenX(player.x()));
        int screenY = (int) Math.round(viewport.toScreenY(player.y()));
        assertThat(output.getRGB(screenX, screenY)).isEqualTo(Color.RED.getRGB());
    }

    @Test
    @DisplayName("이름표에 고정 문자열 대신 참가자의 실제 닉네임을 그린다")
    void drawsActualPlayerName() throws Exception {
        // given
        BufferedImage first = image(1000, 600, Color.BLACK);
        BufferedImage second = image(1000, 600, Color.BLACK);

        // when
        SwingUtilities.invokeAndWait(() -> {
            paint(
                    new DodgeView(
                            () -> List.of(new DodgePlayer(0, "Dong9", 0, 1.5, 1.5, Direction.DOWN)),
                            List::of,
                            assets(image(1000, 600, Color.BLACK)),
                            (character, direction) -> image(10, 10, Color.RED)),
                    first);
            paint(
                    new DodgeView(
                            () -> List.of(new DodgePlayer(0, "박지호", 0, 1.5, 1.5, Direction.DOWN)),
                            List::of,
                            assets(image(1000, 600, Color.BLACK)),
                            (character, direction) -> image(10, 10, Color.RED)),
                    second);
        });

        // then
        assertThat(pixels(first)).isNotEqualTo(pixels(second));
    }

    @Test
    @DisplayName("다시 그릴 때 최신 참가자 목록을 읽어 퇴장한 고양이를 남기지 않는다")
    void redrawsCurrentPlayerList() throws Exception {
        // given
        List<DodgePlayer> players = new ArrayList<>(List.of(
                new DodgePlayer(3, "Dong9", 2, 1.5, 1.5, Direction.DOWN),
                new DodgePlayer(1, "박지호", 0, 3.5, 3.5, Direction.DOWN)));
        BufferedImage before = image(1000, 600, Color.BLACK);
        BufferedImage after = image(1000, 600, Color.BLACK);

        SwingUtilities.invokeAndWait(() -> {
            DodgeView view = new DodgeView(
                    () -> List.copyOf(players),
                    List::of,
                    assets(image(1000, 600, Color.BLACK)),
                    (character, direction) -> image(10, 10, Color.RED));
            paint(view, before);

            // when
            players.removeIf(player -> player.id() == 1);
            paint(view, after);
        });

        // then
        assertThat(before.getRGB(596, 396)).isEqualTo(Color.RED.getRGB());
        assertThat(after.getRGB(596, 396)).isEqualTo(Color.BLACK.getRGB());
        assertThat(after.getRGB(404, 204)).isEqualTo(Color.RED.getRGB());
    }

    private static void paint(DodgeView view, BufferedImage output) {
        view.setSize(output.getWidth(), output.getHeight());
        Graphics2D canvas = output.createGraphics();
        try {
            view.paint(canvas);
        } finally {
            canvas.dispose();
        }
    }

    private static BufferedImage image(int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D canvas = image.createGraphics();
        try {
            canvas.setColor(color);
            canvas.fillRect(0, 0, width, height);
        } finally {
            canvas.dispose();
        }
        return image;
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
