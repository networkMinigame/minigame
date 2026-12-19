package networkgame.client.screen.dodge.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.SwingUtilities;
import networkgame.client.assets.ResourceImages;
import networkgame.client.screen.dodge.model.DodgePlayer;
import networkgame.client.screen.dodge.model.DodgeState;
import networkgame.client.screen.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.screen.dodge.view.assets.DogSprites;
import networkgame.game.dodge.DodgeArena;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DodgeViewTest {
    private static DogSprites dogSprites;

    @Test
    @DisplayName("서버 무적 상태에 따라 해당 고양이의 넘어짐과 원래 모습을 번갈아 그린다")
    void rendersStunnedCatUntilRecovery() throws Exception {
        // given
        BufferedImage output = image(1000, 600, Color.BLACK);
        DodgeAssets sprites = new DodgeAssets(
                image(1000, 600, Color.BLACK),
                dogSprites,
                List.of(image(10, 10, Color.BLUE), image(10, 10, Color.RED)),
                image(10, 10, Color.GRAY));
        SwingUtilities.invokeAndWait(() -> {
            DodgeState state = new DodgeState();
            state.start(List.of(new GamePlayerInfo(3, "cat", 1, 1.5, 1.5)));
            DodgeView view = new DodgeView(
                    state::players, List::of, sprites, (character, direction) -> image(10, 10, Color.GREEN));
            // when
            state.applyPlayerStates(List.of(new GamePlayerState(3, 1.5, 1.5, Direction.DOWN, 2, true)));
            paint(view, output);
            // then
            assertThat(output.getRGB(404, 204)).isEqualTo(Color.RED.getRGB());
            state.applyPlayerStates(List.of(new GamePlayerState(3, 1.5, 1.5, Direction.DOWN, 2, false)));
            paint(view, output);
            assertThat(output.getRGB(404, 204)).isEqualTo(Color.GREEN.getRGB());
        });
    }

    @Test
    @DisplayName("탈락한 고양이는 마지막 위치에 남는다")
    void rendersEliminatedCatAtLastPosition() throws Exception {
        // given
        DodgeState state = new DodgeState();
        state.start(List.of(new GamePlayerInfo(3, "구름", 0, 1.5, 1.5)));
        state.applyPlayerStates(List.of(new GamePlayerState(3, 2.5, 2.5, Direction.DOWN, 0, false)));

        // when
        BufferedImage output = renderEliminationScene(state.players(), Color.WHITE);

        // then
        assertThat(output.getRGB(500, 300)).isNotEqualTo(Color.BLACK.getRGB());
        assertThat(output.getRGB(404, 204)).isEqualTo(Color.BLACK.getRGB());
    }

    @Test
    @DisplayName("탈락한 고양이의 반투명 그림은 배경과 합성된다")
    void rendersEliminatedCatWithTransparency() throws Exception {
        // given
        DodgePlayer eliminated = new DodgePlayer(3, "구름", 0, 2.5, 2.5, Direction.DOWN, 0, true);
        Color translucentWhite = new Color(255, 255, 255, 127);

        // when
        BufferedImage output = renderEliminationScene(List.of(eliminated), translucentWhite);

        // then
        assertThat(output.getRGB(500, 300)).isEqualTo(new Color(127, 127, 127).getRGB());
    }

    @Test
    @DisplayName("탈락한 고양이의 머리 위 이름표는 표시되지 않는다")
    void hidesEliminatedCatNameLabel() throws Exception {
        // given
        DodgePlayer eliminated = new DodgePlayer(3, "구름", 0, 2.5, 2.5, Direction.DOWN, 0, false);
        Rectangle labelArea = new Rectangle(450, 227, 100, 44);
        BufferedImage withoutPlayer = renderEliminationScene(List.of(), Color.WHITE);

        // when
        BufferedImage output = renderEliminationScene(List.of(eliminated), Color.WHITE);

        // then
        assertThat(pixels(output.getSubimage(labelArea.x, labelArea.y, labelArea.width, labelArea.height)))
                .containsExactly(
                        pixels(withoutPlayer.getSubimage(labelArea.x, labelArea.y, labelArea.width, labelArea.height)));
    }

    private static BufferedImage renderEliminationScene(List<DodgePlayer> players, Color eliminatedSpriteColor)
            throws Exception {
        BufferedImage background = image(1000, 600, Color.BLACK);
        BufferedImage output = image(1000, 600, Color.BLACK);
        DodgeAssets sprites = new DodgeAssets(
                background, dogSprites, List.of(image(10, 10, Color.RED)), image(10, 10, eliminatedSpriteColor));
        SwingUtilities.invokeAndWait(() -> paint(
                new DodgeView(() -> players, List::of, sprites, (character, direction) -> image(10, 10, Color.GREEN)),
                output));
        return output;
    }

    @BeforeAll
    static void loadDogs() throws Exception {
        dogSprites = DodgeAssetLoader.load().dogSprites();
    }

    // static 필드는 클래스가 끝나도 남아서, 큰 그림을 다음 테스트 클래스까지 들고 가지 않게 놓아 준다.
    @AfterAll
    static void releaseDogs() {
        dogSprites = null;
    }

    private static DodgeAssets assets(BufferedImage background) {
        return new DodgeAssets(background, dogSprites, List.of(), image(1, 1, new Color(0, 0, 0, 0)));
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

    @Test
    @DisplayName("남은 목숨은 흰 원으로, 잃은 목숨은 검은 원으로 그린다")
    void drawsLifeCirclesForAllPlayers() throws Exception {
        // given
        List<DodgePlayer> players =
                List.of(playerWithLives(2, 1), playerWithLives(0, 3), playerWithLives(3, 0), playerWithLives(1, 2));
        BufferedImage frame = image(800, 480, Color.GRAY);

        // when
        SwingUtilities.invokeAndWait(() -> paint(
                new DodgeView(
                        () -> players, List::of, assets(image(800, 480, Color.GRAY)), (character, direction) -> null),
                frame));

        // then
        for (DodgePlayer player : players) {
            assertLives(frame, player, player.lives());
        }
    }

    @ParameterizedTest
    @CsvSource({"0, true", "1, false"})
    @DisplayName("실제 배경 비율의 작은 창에서 이름표가 패널에 겹칠 때만 아래에 그린다")
    void movesLabelOnlyWhenPanelOverlaps(int character, boolean expectBelow) throws Exception {
        // given
        BufferedImage arena = ResourceImages.read("map/shoulder-bash-arena-grass-v4.png");
        BufferedImage frame = image(320, 180, Color.GRAY);
        DodgeAssets background = assets(image(arena.getWidth(), arena.getHeight(), Color.GRAY));
        DodgePlayer player = new DodgePlayer(7, "Cloud", character, 0.3, 0.3, Direction.DOWN);

        // when
        SwingUtilities.invokeAndWait(() -> paint(
                new DodgeView(() -> List.of(player), List::of, background, (characterNumber, direction) -> null),
                frame));

        // then
        assertThat(hasLabelBelow(frame, arena, player)).isEqualTo(expectBelow);
    }

    private static boolean hasLabelBelow(BufferedImage frame, BufferedImage arena, DodgePlayer player) {
        DodgeViewport viewport =
                DodgeViewport.fitToWindow(frame.getWidth(), frame.getHeight(), arena.getWidth(), arena.getHeight());
        int x = (int) Math.round(viewport.toScreenX(player.x()));
        int y = (int) Math.round(viewport.toScreenY(player.y()));
        int spriteSize = (int) Math.round(viewport.cellSize() * 0.6);
        int spriteBottom = y - spriteSize / 2 + spriteSize;
        int areaSize = spriteSize / 2;
        BufferedImage below = frame.getSubimage(x - areaSize / 2, spriteBottom, areaSize, areaSize);

        // 글꼴에 따라 글자가 덮는 픽셀이 달라지므로 영역 안에 이름표 배경이 있는지 확인한다.
        return Arrays.stream(pixels(below)).anyMatch(pixel -> new Color(pixel).getRed() < Color.GRAY.getRed());
    }

    @Test
    @DisplayName("퇴장하면 해당 참가자의 목숨 패널이 사라진다")
    void clearsLivesOnDeparture() throws Exception {
        // given
        DodgeAssets background = assets(image(800, 480, Color.GRAY));
        BufferedImage frame = image(800, 480, Color.GRAY);
        GamePlayerInfo player = new GamePlayerInfo(7, "구름", 0, 1.5, 1.5);
        SwingUtilities.invokeAndWait(() -> {
            DodgeState state = new DodgeState();
            state.start(List.of(player));
            DodgeView view = new DodgeView(state::players, List::of, background, (character, direction) -> null);
            state.applyPlayerStates(List.of(new GamePlayerState(7, 1.5, 1.5, Direction.DOWN, 1, false)));
            paint(view, frame);
            Rectangle panel = DodgeLivesPanel.layout(state.players(), frame.getWidth(), frame.getHeight())
                    .getFirst()
                    .bounds();

            // when
            state.removeByPlayerId(7);
            paint(view, frame);

            // then
            assertThat(pixels(frame.getSubimage(panel.x, panel.y, panel.width, panel.height)))
                    .containsOnly(Color.GRAY.getRGB());
        });
    }

    private static DodgePlayer playerWithLives(int character, int lives) {
        return new DodgePlayer(10 + character, "참가자" + character, character, 2, 2, Direction.DOWN, lives, false);
    }

    private static void assertLives(BufferedImage frame, DodgePlayer player, int lives) {
        DodgeLivesPanel panel = DodgeLivesPanel.layout(List.of(player), frame.getWidth(), frame.getHeight())
                .getFirst();
        int centerY = (int) panel.bounds().getCenterY();
        for (int i = 0; i < DodgeArena.INITIAL_LIVES; i++) {
            int centerX = panel.circleX(i) + panel.diameter() / 2;
            Color expected = i < lives ? Color.WHITE : Color.BLACK;
            assertThat(frame.getRGB(centerX, centerY)).isEqualTo(expected.getRGB());
        }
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
