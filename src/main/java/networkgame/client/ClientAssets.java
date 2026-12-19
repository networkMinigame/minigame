package networkgame.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Map;
import networkgame.client.assets.CatAssets;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.assets.ResourceImages;
import networkgame.client.screen.dodge.view.assets.DodgeAssetLoader;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.screen.lobby.view.assets.LobbyAssetLoader;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.protocol.MiniGameType;

public record ClientAssets(
        CatAssets catAssets,
        LobbyAssets lobbyAssets,
        DodgeAssets dodgeAssets,
        TrainAssets trainAssets,
        QuitDialogAssets quitDialogAssets,
        BufferedImage loadingBackground,
        Map<MiniGameType, BufferedImage> tutorialImagesByGameType) {
    private static final String LOADING_BACKGROUND = "map/loading-noticeboard.png";

    public ClientAssets {
        tutorialImagesByGameType = Map.copyOf(tutorialImagesByGameType);
    }

    public static ClientAssets load() throws IOException {
        return new ClientAssets(
                CatAssets.load(),
                LobbyAssetLoader.load(),
                DodgeAssetLoader.load(),
                TrainAssets.load(),
                QuitDialogAssets.load(),
                ResourceImages.read(LOADING_BACKGROUND),
                Map.of(
                        MiniGameType.TRAIN, ResourceImages.read("tutorial/train-tutorial.png"),
                        MiniGameType.DODGE, ResourceImages.read("tutorial/dodge-tutorial.png")));
    }
}
