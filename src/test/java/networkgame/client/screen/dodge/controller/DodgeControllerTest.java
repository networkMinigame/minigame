package networkgame.client.screen.dodge.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.swing.SwingUtilities;
import networkgame.client.audio.SoundPlayer.Effect;
import networkgame.client.screen.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.screen.dodge.view.assets.DogSprites;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.DogState;
import networkgame.protocol.GamePlayerInfo;
import networkgame.protocol.GamePlayerState;
import networkgame.protocol.ServerMsg;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DodgeControllerTest {
    private static DogSprites dogs;

    @BeforeAll
    static void loadDogs() throws Exception {
        dogs = DodgeAssetLoader.load().dogs();
    }

    // static 필드는 클래스가 끝나도 남아서, 큰 그림을 다음 테스트 클래스까지 들고 가지 않게 놓아 준다.
    @AfterAll
    static void releaseDogs() {
        dogs = null;
    }

    private static DodgeAssets assets(BufferedImage background) {
        return new DodgeAssets(background, dogs, List.of(), background);
    }

    private static DodgeController audibleGame(List<Effect> played) {
        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
        DodgeController game =
                new DodgeController(assets(image), (character, direction) -> image, ignored -> {}, 7, played::add);
        game.handleServerMessage(new ServerMsg.Start(
                List.of(new GamePlayerInfo(11, "모카", 1, 3, 3), new GamePlayerInfo(7, "구름", 0, 1, 1))));
        return game;
    }

    @Test
    @DisplayName("여러 강아지가 함께 움직여도 단계가 바뀔 때만 한 번 울리고 다음 경기에는 다시 울린다")
    void playsOncePerWavePhaseAndResetsForNextMatch() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<Effect> played = new ArrayList<>();
            DodgeController game = audibleGame(played);
            var warning = new ServerMsg.DogWaveState(List.of(
                    new DogState(9, Direction.DOWN, 0, DogState.Phase.WARNING, 0, 0),
                    new DogState(10, Direction.DOWN, 1, DogState.Phase.WARNING, 1, 0)));
            var charge = new ServerMsg.DogWaveState(List.of(
                    new DogState(9, Direction.DOWN, 0, DogState.Phase.CHARGING, 0, 1),
                    new DogState(10, Direction.DOWN, 1, DogState.Phase.CHARGING, 1, 1)));

            // when
            game.handleServerMessage(warning);
            game.handleServerMessage(warning);
            game.handleServerMessage(charge);
            game.handleServerMessage(new ServerMsg.DogWaveState(List.of(
                    new DogState(9, Direction.DOWN, 0, DogState.Phase.CHARGING, 0, 2),
                    new DogState(11, Direction.RIGHT, 2, DogState.Phase.WARNING, 0, 2))));
            audibleGame(played).handleServerMessage(warning);

            // then
            assertThat(played)
                    .containsExactly(Effect.DOG_WARNING, Effect.CHARGE, Effect.DOG_WARNING, Effect.DOG_WARNING);
        });
    }

    @Test
    @DisplayName("내 목숨이 줄 때만 피격음을 내고 0이 되면 탈락음만 한 번 낸다")
    void ignoresOtherPlayersAndRepeatedHealthSnapshots() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<Effect> played = new ArrayList<>();
            DodgeController game = audibleGame(played);
            var hit = new ServerMsg.GameMoveState(List.of(new GamePlayerState(7, 1, 1, Direction.DOWN, 2, true)));
            var out = new ServerMsg.GameMoveState(List.of(new GamePlayerState(7, 1, 1, Direction.DOWN, 0, false)));

            // when
            game.handleServerMessage(
                    new ServerMsg.GameMoveState(List.of(new GamePlayerState(11, 3, 3, Direction.DOWN, 0, false))));
            game.handleServerMessage(new ServerMsg.Left(11));
            game.handleServerMessage(hit);
            game.handleServerMessage(hit);
            game.handleServerMessage(out);
            game.handleServerMessage(out);

            // then
            assertThat(played).containsExactly(Effect.HIT, Effect.OUT);
        });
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
                    (character, direction) -> {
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
                    (character, direction) -> {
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
    @DisplayName("프레임 이후 누른 방향은 다음 프레임을 기다리지 않고 전송한다")
    void sendsCurrentKeysBetweenFrames() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.updateFrame(Set.of());
            List<ClientMsg> beforeSendCycle = List.copyOf(sent);

            // when
            controller.sendPendingInput(Set.of(Direction.RIGHT));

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
            DodgeController controller = createController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));

            // when
            controller.sendPendingInput(Set.of(Direction.RIGHT, Direction.UP));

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
            DodgeController controller = createController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.sendPendingInput(Set.of(Direction.RIGHT));
            sent.clear();

            // when
            controller.sendPendingInput(Set.of(Direction.RIGHT));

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
            DodgeController controller = createController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            controller.sendPendingInput(Set.of(Direction.RIGHT));
            sent.clear();

            // when
            controller.sendPendingInput(Set.of());
            controller.sendPendingInput(Set.of());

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
            DodgeController controller = createController(sent);

            // when
            controller.sendPendingInput(Set.of(Direction.RIGHT));

            // then
            assertThat(sent).isEmpty();
        });
    }

    @Test
    @DisplayName("키 수집 집합이 바뀌어도 직전 전송 값은 유지된다")
    void snapshotsLastSentDirections() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            List<ClientMsg> sent = new ArrayList<>();
            DodgeController controller = createController(sent);
            controller.handleServerMessage(new ServerMsg.Start(List.of()));
            Set<Direction> pressed = EnumSet.of(Direction.RIGHT);
            controller.sendPendingInput(pressed);

            // when
            pressed.clear();
            controller.sendPendingInput(pressed);

            // then
            assertThat(sent)
                    .containsExactly(
                            new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT)),
                            new ClientMsg.GameMoveInput(Set.of()));
        });
    }

    @Test
    @DisplayName("이동 중 화면을 비활성화하면 한 번만 정지하고 이후 입력을 막는다")
    void stopsOnceOnDeactivation() throws Exception {
        // given
        List<ClientMsg> sent = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            DodgeController controller = createController(sent);

            // when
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
    @DisplayName("오른쪽 키를 눌러도 서버가 보낸 방향이 왼쪽이면 고양이는 왼쪽을 본다")
    void rendersServerDirection() throws Exception {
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
            controller.handleServerMessage(new ServerMsg.Start(List.of(new GamePlayerInfo(1, "박지호", 0, 3.5, 3.5))));

            // when
            controller.handleServerMessage(
                    new ServerMsg.GameMoveState(List.of(new GamePlayerState(1, 3, 3, Direction.LEFT, 3, false))));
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
