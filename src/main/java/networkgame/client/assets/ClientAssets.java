package networkgame.client.assets;

import networkgame.client.dodge.view.assets.DodgeAssets;
import networkgame.client.lobby.view.assets.LobbyAssets;

public record ClientAssets(LobbyAssets lobby, DodgeAssets dodge, QuitDialogAssets quitDialog) {}
