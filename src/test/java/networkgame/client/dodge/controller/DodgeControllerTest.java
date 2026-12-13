package networkgame.client.dodge.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;
import networkgame.client.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.client.dodge.view.assets.DogSprites;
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
            DodgeController controller = new DodgeController(assets(background), character -> {
                drawnCharacters.add(character);
                return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
            });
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
            DodgeController controller = new DodgeController(assets(background), character -> {
                drawnCharacters.add(character);
                return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
            });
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
            DodgeController controller = new DodgeController(assets(background), character -> {
                drawnCharacters.add(character);
                return new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
            });

            // when
            render(controller);
        });

        // then
        assertThat(drawnCharacters).isEmpty();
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
