package networkgame.client.dodge.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;
import networkgame.client.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.client.dodge.view.assets.DogSprites;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeControllerTest {
    private static DogSprites dogs;

    @BeforeAll
    static void loadDogs() throws Exception {
        dogs = DodgeAssetLoader.load(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB))
                .dogs();
    }

    private static DodgeAssets assets(BufferedImage background) {
        return new DodgeAssets(background, dogs);
    }

    @Test
    @DisplayName("경기 컨트롤러가 LEFT를 받으면 해당 참가자는 화면에서 사라진다")
    void removesDepartedPlayerFromView() throws Exception {
        // given
        BufferedImage background = new BufferedImage(1000, 600, BufferedImage.TYPE_INT_ARGB);
        ServerMsg.Start start = new ServerMsg.Start(
                List.of(new GamePlayerInfo(0, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
        List<Integer> drawnCharacters = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = new DodgeController(
                    assets(background),
                    (character, direction) -> {
                        drawnCharacters.add(character);
                        return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
                    },
                    message -> {});
            controller.handleServerMessage(start);

            // when
            controller.handleServerMessage(new ServerMsg.Left(0));
            render(controller);
        });

        // then
        assertThat(drawnCharacters).containsExactly(0);
    }

    @Test
    @DisplayName("경기 컨트롤러가 중복 START를 받아도 퇴장한 참가자를 다시 그리지 않는다")
    void ignoresDuplicateStartAfterLeave() throws Exception {
        // given
        BufferedImage background = new BufferedImage(1000, 600, BufferedImage.TYPE_INT_ARGB);
        ServerMsg.Start start = new ServerMsg.Start(
                List.of(new GamePlayerInfo(0, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5)));
        List<Integer> drawnCharacters = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = new DodgeController(
                    assets(background),
                    (character, direction) -> {
                        drawnCharacters.add(character);
                        return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
                    },
                    message -> {});
            controller.handleServerMessage(start);
            controller.handleServerMessage(new ServerMsg.Left(0));

            // when
            controller.handleServerMessage(start);
            render(controller);
        });

        // then
        assertThat(drawnCharacters).containsExactly(0);
    }

    @Test
    @DisplayName("경기 화면을 준비해도 START 전에는 참가자를 생성하지 않는다")
    void waitsForStartBeforeAddingPlayers() throws Exception {
        // given
        BufferedImage background = new BufferedImage(1000, 600, BufferedImage.TYPE_INT_ARGB);
        List<Integer> drawnCharacters = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = new DodgeController(
                    assets(background),
                    (character, direction) -> {
                        drawnCharacters.add(character);
                        return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
                    },
                    message -> {});

            // when
            render(controller);
        });

        // then
        assertThat(drawnCharacters).isEmpty();
    }

    @Test
    @DisplayName("방향 집합이 바뀔 때만 단일·대각선·정지 입력을 보낸다")
    void sendsOnlyChangedDirections() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = createController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            Set<Direction> pressed = EnumSet.of(Direction.RIGHT);

            // when
            controller.sendPendingInput(pressed);
            controller.sendPendingInput(pressed);
            pressed.add(Direction.UP);
            controller.sendPendingInput(pressed);
            pressed.clear();
            controller.sendPendingInput(pressed);
            controller.sendPendingInput(pressed);
        });

        // then
        assertThat(sent)
                .containsExactly(
                        new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)),
                        new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT, Direction.UP)),
                        new ClientMsg.GameMoveInput(Set.of()));
    }

    @Test
    @DisplayName("START 전에는 입력을 막고 이동 중 화면을 비활성화하면 한 번만 정지한다")
    void stopsOnceOnDeactivation() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = createController(sent);

            // when
            controller.sendPendingInput(Set.of(Direction.LEFT));
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.sendPendingInput(Set.of());
            controller.sendPendingInput(Set.of(Direction.UP));
            controller.deactivate();
            controller.deactivate();
            controller.sendPendingInput(Set.of(Direction.DOWN));
        });

        // then
        assertThat(sent)
                .containsExactly(
                        new ClientMsg.GameMoveInput(Set.of(Direction.UP)), new ClientMsg.GameMoveInput(Set.of()));
    }

    @Test
    @DisplayName("서버 방향으로 그리며 퇴장 뒤 늦게 도착한 상태로 고양이를 복원하지 않는다")
    void rendersServerDirectionAfterLeave() throws Exception {
        // given
        List<Direction> drawnDirections = new ArrayList<>();
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = new DodgeController(
                    assets(image),
                    (character, direction) -> {
                        drawnDirections.add(direction);
                        return image;
                    },
                    message -> {});
            controller.handleServerMessage(new ServerMsg.Start(
                    List.of(new GamePlayerInfo(0, "Dong9", 2, 1.5, 1.5), new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5))));
            controller.handleServerMessage(new ServerMsg.Left(0));

            // when
            controller.handleServerMessage(new ServerMsg.GameMoveState(
                    List.of(new GamePlayerState(0, 2, 1, Direction.UP), new GamePlayerState(1, 3, 3, Direction.LEFT))));
            controller.updateFrame(Set.of(Direction.RIGHT));
            render(controller);
        });

        // then
        assertThat(drawnDirections).containsExactly(Direction.LEFT);
    }

    private static DodgeController createController(List<ClientMsg> sent) {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        return new DodgeController(assets(image), (character, direction) -> image, sent::add);
    }

    private static void render(DodgeController controller) {
        controller.view().setSize(1000, 600);
        BufferedImage image = new BufferedImage(1000, 600, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            controller.view().paint(graphics);
        } finally {
            graphics.dispose();
        }
    }
}
