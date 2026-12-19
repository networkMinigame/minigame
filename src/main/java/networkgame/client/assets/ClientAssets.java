package networkgame.client.assets;

import java.awt.image.BufferedImage;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;
import networkgame.client.screen.train.view.assets.TrainAssets;

public record ClientAssets(
        CatAssets cats,
        LobbyAssets lobby,
        DodgeAssets dodge,
        TrainAssets train,
        QuitDialogAssets quitDialog,
        BufferedImage loadingBackground) {}
