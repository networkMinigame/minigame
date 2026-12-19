package networkgame.client.screen.train.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.screen.train.view.CatSpriteLookup;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.PassengerState;
import networkgame.protocol.PlayerPassengers;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainControllerTest {
    private static final int LOCAL_PLAYER_ID = 0;
    private static final ServerMsg.Start START_WITH_LOCAL_PLAYER = new ServerMsg.Start(
            List.of(new GamePlayerInfo(0, "모카", 0, 640, 676), new GamePlayerInfo(1, "구름", 1, 640, 676)));
    private static final int VIEW_WIDTH = 1000;
    private static final int VIEW_HEIGHT = 600;
    // 2×2 전체를 비율을 유지해 맞추면 칸 가운데가 이 픽셀들에 온다.
    private static final int LEFT_CELL_CENTER_X = 250;
    private static final int RIGHT_CELL_CENTER_X = 750;
    private static final int TOP_CELL_CENTER_Y = 160;
    private static final int BOTTOM_CELL_CENTER_Y = 440;
    // 칸 픽셀 (1110, 40)~(1230, 240)은 오른쪽 위 카운터의 화살표와 숫자를 감싼다. 위 칸에서는 이 사각형이 아래 픽셀에 온다.
    private static final Rectangle LEFT_CELL_COUNTER = new Rectangle(433, 34, 47, 79);
    private static final Rectangle RIGHT_CELL_COUNTER = new Rectangle(933, 34, 47, 79);
    // 참가자가 첫 화면 가운데에 있으면 칸 가운데는 객차 (640, 360)이다. 이 발 위치의 승객 그림은 그 점을 덮는다.
    private static final PassengerState PASSENGER_OVER_CELL_CENTER =
            new PassengerState(0, 0, 640, 420, 600, Direction.RIGHT);
    private static final ServerMsg.TrainPassengers PASSENGERS_OF_SECOND_PLAYER =
            new ServerMsg.TrainPassengers(List.of(new PlayerPassengers(1, List.of(PASSENGER_OVER_CELL_CENTER))));

    // 칸에 무언가 그려졌는지만 보므로 고양이는 단색 그림 하나로 대신한다.
    private static final CatSpriteLookup ANY_CAT = (character, direction, walking, tick) -> solidCat();

    private static TrainAssets trainAssets;
    private final List<Effect> playedEffects = new ArrayList<>();

    @BeforeAll
    static void loadAssets() throws Exception {
        trainAssets = TrainAssets.load();
    }

    // static 필드는 클래스가 끝나도 남아서, 큰 그림을 다음 테스트 클래스까지 들고 가지 않게 놓아 준다.
    @AfterAll
    static void releaseAssets() {
        trainAssets = null;
    }

    @Test
    @DisplayName("열차 시작을 중복 수신해도 문 효과음은 한 번만 난다")
    void playsDoorOnlyOnFirstStart() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();

        // when
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
        });

        // then
        assertThat(playedEffects).containsExactly(Effect.TRAIN_DOOR);
    }

    @Test
    @DisplayName("경기 시작 전에는 방향 입력을 보내지 않는다")
    void doesNotSendMoveInputBeforeStart() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, sent::add);

            // when
            trainController.sendPendingInput(Set.of(Direction.RIGHT));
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
            TrainController trainController = new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, sent::add);
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            trainController.sendPendingInput(Set.of(Direction.LEFT));
        });

        // then
        assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of(Direction.LEFT)));
    }

    @Test
    @DisplayName("이동 중 화면을 비활성화하면 한 번만 정지하고 이후 입력을 막는다")
    void stopsOnceOnDeactivation() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, sent::add);
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            trainController.sendPendingInput(Set.of(Direction.RIGHT));

            // when
            trainController.deactivate();
            trainController.deactivate();
            trainController.sendPendingInput(Set.of(Direction.LEFT));
        });

        // then
        assertThat(sent)
                .containsExactly(
                        new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)), new ClientMsg.GameMoveInput(Set.of()));
    }

    @Test
    @DisplayName("센 수가 바뀔 때마다 새 값을 보낸다")
    void sendsChangedCounts() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);

            // when
            trainController.onKeyPresses(List.of(Direction.UP));
            trainController.onKeyPresses(List.of(Direction.DOWN));
        });

        // then
        assertThat(sent).containsExactly(new ClientMsg.TrainCount(1), new ClientMsg.TrainCount(0));
        assertThat(playedEffects).containsExactly(Effect.TRAIN_DOOR, Effect.TRAIN_COUNT_UP, Effect.TRAIN_COUNT_DOWN);
    }

    @Test
    @DisplayName("키를 누르고 있어도 같은 수를 다시 보내지 않는다")
    void skipsUnchangedCounts() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);
            trainController.onKeyPresses(List.of(Direction.UP));

            // when
            trainController.updateFrame(Set.of(Direction.UP));
        });

        // then
        assertThat(sent).containsExactly(new ClientMsg.TrainCount(1));
        assertThat(playedEffects).containsExactly(Effect.TRAIN_DOOR, Effect.TRAIN_COUNT_UP);
    }

    @Test
    @DisplayName("0에서 아래 키를 눌러도 답을 보내지 않는다")
    void skipsCountAtLowerBound() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);

            // when
            trainController.onKeyPresses(List.of(Direction.DOWN));
        });

        // then
        assertThat(sent).isEmpty();
        assertThat(playedEffects).containsExactly(Effect.TRAIN_DOOR);
    }

    @Test
    @DisplayName("열차 화면이 비활성화되면 더 이상 답을 보내지 않는다")
    void stopsSendingCountsOnDeactivation() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);
            trainController.deactivate();

            // when
            trainController.onKeyPresses(List.of(Direction.UP));
        });

        // then
        assertThat(sent).isEmpty();
        assertThat(playedEffects).containsExactly(Effect.TRAIN_DOOR);
    }

    private TrainController startedController(List<ClientMsg> sent) {
        TrainController trainController =
                new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, sent::add, playedEffects::add);
        trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
        return trainController;
    }

    @Test
    @DisplayName("경기 중 위 키를 누르고 있으면 한 번만 센다")
    void countsHeldUpKeyOnce() throws Exception {
        // given
        int[] count = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            trainController.onKeyPresses(List.of(Direction.UP));
            trainController.updateFrame(Set.of(Direction.UP));
            trainController.updateFrame(Set.of(Direction.UP));
            count[0] = trainController.localCount();
        });

        // then
        assertThat(count[0]).isEqualTo(1);
    }

    @Test
    @DisplayName("한 프레임에 여러 번 누르면 0 아래로 내려가지 않도록 순서대로 세고 최종 값만 보낸다")
    void sendsOneCountForOrderedTapsInOneFrame() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);

            // when
            trainController.onKeyPresses(
                    List.of(Direction.DOWN, Direction.UP, Direction.UP, Direction.UP, Direction.DOWN));
        });

        // then
        assertThat(sent).containsExactly(new ClientMsg.TrainCount(2));
    }

    @Test
    @DisplayName("같은 프레임에 위 키와 아래 키를 눌러 센 수가 그대로면 보내지 않는다")
    void skipsUnchangedCountAfterOppositeTaps() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController = startedController(sent);

            // when
            trainController.onKeyPresses(List.of(Direction.UP, Direction.DOWN));
        });

        // then
        assertThat(sent).isEmpty();
    }

    @Test
    @DisplayName("위 키를 뗐다가 다시 누르면 또 센다")
    void countsUpKeyAgainAfterRelease() throws Exception {
        // given
        int[] count = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            trainController.onKeyPresses(List.of(Direction.UP));
            trainController.updateFrame(Set.of());

            // when
            trainController.onKeyPresses(List.of(Direction.UP));
            count[0] = trainController.localCount();
        });

        // then
        assertThat(count[0]).isEqualTo(2);
    }

    @Test
    @DisplayName("아래 키를 누르면 센 수를 하나 줄인다")
    void countsDownWithDownKey() throws Exception {
        // given
        int[] count = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            trainController.onKeyPresses(List.of(Direction.UP));
            trainController.updateFrame(Set.of());

            // when
            trainController.onKeyPresses(List.of(Direction.DOWN));
            count[0] = trainController.localCount();
        });

        // then
        assertThat(count[0]).isZero();
    }

    @Test
    @DisplayName("경기 시작 전에는 위 키를 세지 않는다")
    void doesNotCountBeforeStart() throws Exception {
        // given
        int[] count = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});

            // when
            trainController.onKeyPresses(List.of(Direction.UP));
            count[0] = trainController.localCount();
        });

        // then
        assertThat(count[0]).isZero();
    }

    @Test
    @DisplayName("센 수 카운터는 내 칸에만 그린다")
    void drawsCounterOnlyInLocalCell() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            rendered[0] = render(trainController);
        });

        // then
        assertThat(pixelsIn(rendered[0], LEFT_CELL_COUNTER)).isNotEqualTo(pixelsIn(rendered[0], RIGHT_CELL_COUNTER));
    }

    @Test
    @DisplayName("경기 시작 전에는 왼쪽 위 칸에 객차를 그리지 않는다")
    void drawsNothingBeforeStart() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});

            // when
            rendered[0] = render(trainController);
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
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            rendered[0] = render(trainController);
        });

        // then
        assertThat(topLeftCellCenter(rendered[0])).isNotEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("START 두 번째 참가자는 오른쪽 위 칸에 그린다")
    void drawsSecondPlayerInTopRightCell() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            rendered[0] = render(trainController);
        });

        // then
        assertThat(topRightCellCenter(rendered[0])).isNotEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("참가자가 없는 칸은 비워 둔다")
    void leavesCellWithoutPlayerEmpty() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);

            // when
            rendered[0] = render(trainController);
        });

        // then
        assertThat(bottomLeftCellCenter(rendered[0])).isEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("나간 참가자의 칸은 비운다")
    void emptiesCellOfLeftPlayer() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            trainController.handleServerMessage(new ServerMsg.Left(LOCAL_PLAYER_ID));

            // when
            rendered[0] = render(trainController);
        });

        // then
        assertThat(topLeftCellCenter(rendered[0])).isEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("앞 참가자가 나가도 남은 참가자는 제 칸에 그린다")
    void keepsRemainingPlayerInOwnCell() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            trainController.handleServerMessage(new ServerMsg.Left(LOCAL_PLAYER_ID));

            // when
            rendered[0] = render(trainController);
        });

        // then
        assertThat(topRightCellCenter(rendered[0])).isNotEqualTo(Color.BLACK);
    }

    @Test
    @DisplayName("한 프레임을 그릴 때 참가자마다 고른 고양이 번호를 START 순서대로 넘긴다")
    void looksUpEachChosenCatInStartOrder() throws Exception {
        // given: 순서가 뒤바뀌거나 한 번호로 고정되면 드러나도록 서로 다른 고양이를 START 순서와 다르게 고른다.
        ServerMsg.Start startWithDistinctCats = new ServerMsg.Start(List.of(
                new GamePlayerInfo(0, "모카", 2, 640, 676),
                new GamePlayerInfo(1, "구름", 0, 640, 676),
                new GamePlayerInfo(2, "강", 3, 640, 676)));
        List<Integer> requestedCats = new ArrayList<>();
        CatSpriteLookup recordingCats = (character, direction, walking, tick) -> {
            requestedCats.add(character);
            return solidCat();
        };
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, recordingCats, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(startWithDistinctCats);

            // when
            render(trainController);
        });

        // then
        assertThat(requestedCats).containsExactly(2, 0, 3);
    }

    @Test
    @DisplayName("서버에서 받은 승객을 그 참가자의 칸에 그린다")
    void drawsReceivedPassengersInTheirPlayerCell() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[2];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            rendered[0] = render(trainController);

            // when
            trainController.handleServerMessage(PASSENGERS_OF_SECOND_PLAYER);
            rendered[1] = render(trainController);
        });

        // then
        assertThat(topRightCellCenter(rendered[1])).isNotEqualTo(topRightCellCenter(rendered[0]));
    }

    @Test
    @DisplayName("다른 참가자의 승객은 내 칸에 그리지 않는다")
    void doesNotDrawOtherPlayersPassengersInLocalCell() throws Exception {
        // given
        BufferedImage[] rendered = new BufferedImage[2];
        SwingUtilities.invokeAndWait(() -> {
            TrainController trainController =
                    new TrainController(trainAssets, ANY_CAT, LOCAL_PLAYER_ID, serverMsg -> {});
            trainController.handleServerMessage(START_WITH_LOCAL_PLAYER);
            rendered[0] = render(trainController);

            // when
            trainController.handleServerMessage(PASSENGERS_OF_SECOND_PLAYER);
            rendered[1] = render(trainController);
        });

        // then
        assertThat(topLeftCellCenter(rendered[1])).isEqualTo(topLeftCellCenter(rendered[0]));
    }

    private static BufferedImage render(TrainController trainController) {
        trainController.view().setSize(VIEW_WIDTH, VIEW_HEIGHT);
        BufferedImage image = new BufferedImage(VIEW_WIDTH, VIEW_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            trainController.view().paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static BufferedImage solidCat() {
        BufferedImage cat = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = cat.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, 8, 8);
        graphics.dispose();
        return cat;
    }

    private static int[] pixelsIn(BufferedImage image, Rectangle area) {
        return image.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width);
    }

    private static Color topLeftCellCenter(BufferedImage image) {
        return new Color(image.getRGB(LEFT_CELL_CENTER_X, TOP_CELL_CENTER_Y));
    }

    private static Color topRightCellCenter(BufferedImage image) {
        return new Color(image.getRGB(RIGHT_CELL_CENTER_X, TOP_CELL_CENTER_Y));
    }

    private static Color bottomLeftCellCenter(BufferedImage image) {
        return new Color(image.getRGB(LEFT_CELL_CENTER_X, BOTTOM_CELL_CENTER_Y));
    }
}
