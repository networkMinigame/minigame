package networkgame.client.minigame.train.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;
import networkgame.client.minigame.train.view.assets.TrainAssets;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainControllerTest {
    private static final int LOCAL_PLAYER_ID = 0;
    private static final ServerMsg.Start START_WITH_LOCAL_PLAYER = new ServerMsg.Start(
            List.of(new GamePlayerInfo(0, "모카", 0, 640, 676), new GamePlayerInfo(1, "구름", 1, 640, 676)));
    private static final int VIEW_WIDTH = 1000;
    private static final int VIEW_HEIGHT = 600;
    // 2×2 전체를 비율을 유지해 맞추면 왼쪽 위 칸의 가운데가 이 픽셀에 온다.
    private static final int TOP_LEFT_CELL_CENTER_X = 250;
    private static final int TOP_LEFT_CELL_CENTER_Y = 160;

    private static TrainAssets trainAssets;

    @BeforeAll
    static void loadAssets() throws Exception {
        trainAssets = TrainAssets.load();
    }

    @Test
    @DisplayName("경기 시작 전에는 방향 입력을 보내지 않는다")
    void doesNotSendMoveInputBeforeStart() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, LOCAL_PLAYER_ID, sent::add);

            // when
            controller.sendPendingInput(Set.of(Direction.RIGHT));
        });

        // then
        assertThat(sent).isEmpty();
    }

    @Test
    @DisplayName("경기가 시작되면 누른 방향을 보낸다")
    void sendsPressedDirectionsAfterStart() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, LOCAL_PLAYER_ID, sent::add);
            controller.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            controller.sendPendingInput(Set.of(Direction.LEFT));
        });

        // then
        assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of(Direction.LEFT)));
    }

    @Test
    @DisplayName("같은 방향을 유지하면 전송 주기가 다시 와도 중복해서 보내지 않는다")
    void skipsUnchangedMoveInput() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, LOCAL_PLAYER_ID, sent::add);
            controller.handleServerMessage(START_WITH_LOCAL_PLAYER);
            controller.sendPendingInput(Set.of(Direction.RIGHT));

            // when
            controller.sendPendingInput(Set.of(Direction.RIGHT));
        });

        // then
        assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)));
    }

    @Test
    @DisplayName("이동 중 화면을 비활성화하면 한 번만 정지하고 이후 입력을 막는다")
    void stopsOnceOnDeactivation() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, LOCAL_PLAYER_ID, sent::add);
            controller.handleServerMessage(START_WITH_LOCAL_PLAYER);
            controller.sendPendingInput(Set.of(Direction.RIGHT));

            // when
            controller.deactivate();
            controller.deactivate();
            controller.sendPendingInput(Set.of(Direction.LEFT));
        });

        // then
        assertThat(sent)
                .containsExactly(
                        new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)), new ClientMsg.GameMoveInput(Set.of()));
    }

    @Test
    @DisplayName("경기 시작 전에는 왼쪽 위 칸에 객차를 그리지 않는다")
    void drawsNothingBeforeStart() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, LOCAL_PLAYER_ID, serverMsg -> {});

            // when
            rendered[0] = render(controller);
        });

        // then
        assertThat(topLeftCellCenter(rendered[0])).isEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("START 명단에 내가 있으면 왼쪽 위 칸에 내 객차를 그린다")
    void drawsLocalPlayerCellAfterStart() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, LOCAL_PLAYER_ID, serverMsg -> {});
            controller.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            rendered[0] = render(controller);
        });

        // then
        assertThat(topLeftCellCenter(rendered[0])).isNotEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("START 명단에 내 ID가 없으면 다른 참가자의 객차를 대신 그리지 않는다")
    void doesNotDrawOtherPlayerInPlaceOfLocalPlayer() throws Exception {
        // given
        int absentPlayerId = 9;
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController controller = new TrainController(trainAssets, absentPlayerId, serverMsg -> {});
            controller.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            rendered[0] = render(controller);
        });

        // then
        assertThat(topLeftCellCenter(rendered[0])).isEqualTo(Color.BLACK);
    }

    private static BufferedImage render(TrainController controller) {
        controller.view().setSize(VIEW_WIDTH, VIEW_HEIGHT);
        BufferedImage image = new BufferedImage(VIEW_WIDTH, VIEW_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            controller.view().paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static Color topLeftCellCenter(BufferedImage image) {
        return new Color(image.getRGB(TOP_LEFT_CELL_CENTER_X, TOP_LEFT_CELL_CENTER_Y));
    }
}
