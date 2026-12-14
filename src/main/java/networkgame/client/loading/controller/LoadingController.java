package networkgame.client.loading.controller;

import java.awt.image.BufferedImage;
import java.util.Set;
import javax.swing.JComponent;
import networkgame.client.controller.ScreenController;
import networkgame.client.loading.view.LoadingView;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;

/** 경기 시작 전까지 로딩 배경만 보여 준다. 입력과 서버 메시지는 다루지 않는다. */
public final class LoadingController implements ScreenController {
    private final LoadingView view;
    private final long loadingStartedNanos;

    public LoadingController(BufferedImage loadingBackground, long loadingStartedNanos) {
        this.loadingStartedNanos = loadingStartedNanos;
        this.view = new LoadingView(loadingBackground);
    }

    @Override
    public JComponent view() {
        return view;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 로딩";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {}

    @Override
    public void updateFrame(Set<Direction> pressed) {}
}
