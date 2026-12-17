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
                    character -> {
                        drawnCharacters.add(character);
                        return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
                    },
                    serverMsg -> {});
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
                    character -> {
                        drawnCharacters.add(character);
                        return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
                    },
                    serverMsg -> {});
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
                    character -> {
                        drawnCharacters.add(character);
                        return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
                    },
                    serverMsg -> {});

            // when
            render(controller);
        });

        // then
        assertThat(drawnCharacters).isEmpty();
    }

    @Test
    @DisplayName("방향 입력은 프레임에서 보관하고 전송 주기에 보낸다")
    void sendsMoveInputOnSendCycle() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.updateFrame(Set.of(Direction.RIGHT));
            List<ClientMsg> beforeSendCycle = List.copyOf(sent);

            // when
            controller.sendPendingInput();

            // then
            assertThat(beforeSendCycle).isEmpty();
            assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        });
    }

    @Test
    @DisplayName("대각선 입력은 두 방향을 함께 보낸다")
    void sendsBothDirectionsForDiagonalInput() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.updateFrame(Set.of(Direction.RIGHT, Direction.UP));

            // when
            controller.sendPendingInput();

            // then
            assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT, Direction.UP)));
        });
    }

    @Test
    @DisplayName("같은 방향을 유지하면 전송 주기가 다시 와도 중복해서 보내지 않는다")
    void skipsUnchangedMoveInput() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.updateFrame(Set.of(Direction.RIGHT));
            controller.sendPendingInput();
            sent.clear();

            // when
            controller.updateFrame(Set.of(Direction.RIGHT));
            controller.sendPendingInput();

            // then
            assertThat(sent).isEmpty();
        });
    }

    @Test
    @DisplayName("누른 키가 없어지면 빈 방향을 한 번 보낸다")
    void sendsEmptyInputWhenKeysAreReleased() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.updateFrame(Set.of(Direction.RIGHT));
            controller.sendPendingInput();
            sent.clear();

            // when
            controller.updateFrame(Set.of());
            controller.sendPendingInput();
            controller.sendPendingInput();

            // then
            assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of()));
        });
    }

    @Test
    @DisplayName("경기 시작 전에는 방향 입력을 보내지 않는다")
    void doesNotSendMoveInputBeforeStart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);

            // when
            controller.updateFrame(Set.of(Direction.RIGHT));
            controller.sendPendingInput();

            // then
            assertThat(sent).isEmpty();
        });
    }

    @Test
    @DisplayName("키 수집 집합이 나중에 바뀌어도 보관한 프레임 입력은 변하지 않는다")
    void copiesPressedDirectionsBeforeSending() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            Set<Direction> pressed = EnumSet.of(Direction.RIGHT);
            controller.updateFrame(pressed);
            pressed.clear();

            // when
            controller.sendPendingInput();

            // then
            assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
        });
    }

    @Test
    @DisplayName("화면을 비활성화하면 정지 입력을 보내고 이후 입력은 보내지 않는다")
    void stopsMoveInputWhenDeactivated() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createInputController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.updateFrame(Set.of(Direction.RIGHT));
            controller.sendPendingInput();
            sent.clear();

            // when
            controller.deactivate();
            controller.deactivate();
            controller.updateFrame(Set.of(Direction.UP));
            controller.sendPendingInput();

            // then
            assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of()));
        });
    }

    private static DodgeController createInputController(List<ClientMsg> sent) {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        return new DodgeController(assets(image), character -> image, sent::add);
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
