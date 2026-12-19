package networkgame.client.assets;

import java.awt.image.BufferedImage;
import java.util.Map;
import networkgame.client.screen.dodge.view.assets.DodgeAssets;
import networkgame.client.screen.lobby.view.assets.LobbyAssets;
import networkgame.client.screen.train.view.assets.TrainAssets;
import networkgame.protocol.MiniGameType;

public record ClientAssets(
        CatAssets cats,
        LobbyAssets lobby,
        DodgeAssets dodge,
        TrainAssets train,
        QuitDialogAssets quitDialog,
        BufferedImage loadingBackground,
        Map<MiniGameType, BufferedImage> tutorials) {
    public ClientAssets {
        tutorials = Map.copyOf(tutorials);
    }
}
