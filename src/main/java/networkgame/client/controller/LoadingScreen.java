package networkgame.client.controller;

import networkgame.protocol.MiniGameType;

public interface LoadingScreen extends ScreenController {
    void showTutorialWhenLoaded(MiniGameType gameType, Runnable onFinished);
}
