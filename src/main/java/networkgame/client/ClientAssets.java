package networkgame.client;

import java.awt.image.BufferedImage;
import java.util.Map;
import networkgame.client.assets.CatAssets;
import networkgame.client.assets.QuitDialogAssets;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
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
    public ClientAssets {
        tutorialImagesByGameType = Map.copyOf(tutorialImagesByGameType);
    }
}
