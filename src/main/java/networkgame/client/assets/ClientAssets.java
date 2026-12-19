package networkgame.client.assets;

import java.awt.image.BufferedImage;
import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.client.lobby.view.assets.LobbyAssets;
import networkgame.client.minigame.train.view.assets.TrainAssets;

public record ClientAssets(
        CatAssets cats,
        LobbyAssets lobby,
        DodgeAssets dodge,
        TrainAssets train,
        QuitDialogAssets quitDialog,
        BufferedImage loadingBackground) {}
