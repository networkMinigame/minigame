package networkgame.client.screen.loading.controller;

import java.awt.image.BufferedImage;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import javax.swing.JComponent;
import networkgame.client.controller.ScreenController;
import networkgame.client.screen.loading.model.LoadingProgress;
import networkgame.client.screen.loading.view.LoadingView;
import networkgame.protocol.Direction;
import networkgame.protocol.ServerMsg;

/** 공용 프레임 타이머에 맞춰 로딩 진행률을 갱신한다. */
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
    public void updateFrame(Set<Direction> pressed) {
        long elapsedNanos = System.nanoTime() - loadingStartedNanos;
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
        view.setProgress(LoadingProgress.fractionAt(elapsedMillis));
    }
}
