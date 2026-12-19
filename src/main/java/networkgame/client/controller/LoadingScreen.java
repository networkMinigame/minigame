package networkgame.client.controller;

import networkgame.protocol.MiniGameType;

public interface LoadingScreen extends ScreenController {
    void prepareTutorial(MiniGameType gameType, Runnable onFinished);
}
