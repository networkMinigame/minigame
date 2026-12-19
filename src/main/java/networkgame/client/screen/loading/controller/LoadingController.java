package networkgame.client.screen.loading.controller;

import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongSupplier;
import javax.swing.JComponent;
import networkgame.client.controller.LoadingScreen;
import networkgame.client.screen.loading.model.LoadingProgress;
import networkgame.client.screen.loading.view.LoadingStageView;
import networkgame.protocol.Direction;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;

/** 로딩 진행 표시와 튜토리얼 카운트다운을 공용 프레임 타이머로 갱신한다. */
public final class LoadingController implements LoadingScreen {
    private final LoadingStageView loadingStageView;
    private final Map<MiniGameType, BufferedImage> tutorialImagesByGameType;
    private final LongSupplier nanoTimeSupplier;
    private final LoadingProgress loadingProgress;
    private BufferedImage tutorialImage;
    private Runnable onTutorialFinished;

    public LoadingController(
            BufferedImage loadingBackground,
            Map<MiniGameType, BufferedImage> tutorialImagesByGameType,
            LongSupplier nanoTimeSupplier) {
        this.tutorialImagesByGameType = Map.copyOf(tutorialImagesByGameType);
        this.nanoTimeSupplier = nanoTimeSupplier;
        loadingProgress = new LoadingProgress(nanoTimeSupplier.getAsLong());
        loadingStageView = new LoadingStageView(loadingBackground);
    }

    @Override
    public void prepareTutorial(MiniGameType gameType, Runnable onTutorialFinished) {
        tutorialImage = Objects.requireNonNull(tutorialImagesByGameType.get(gameType), "경기 튜토리얼 이미지가 필요합니다.");
        this.onTutorialFinished = onTutorialFinished;
    }

    @Override
    public JComponent view() {
        return loadingStageView;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 로딩";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {}

    @Override
    public void updateFrame(Set<Direction> pressed) {
        long now = nanoTimeSupplier.getAsLong();
        if (loadingProgress.hasStartedTutorial()) {
            updateCountdown(now);
            return;
        }
        loadingStageView.showLoadingProgress(loadingProgress.loadingFraction(now));
        if (canStartTutorial(now)) startTutorial(now);
    }

    private boolean canStartTutorial(long nowNanos) {
        return onTutorialFinished != null && loadingProgress.hasFinishedLoading(nowNanos);
    }

    private void startTutorial(long nowNanos) {
        loadingProgress.startTutorial(nowNanos);
        loadingStageView.showTutorial(tutorialImage);
    }

    private void updateCountdown(long now) {
        if (onTutorialFinished == null) return;
        long remainingMillis = loadingProgress.remainingTutorialMillis(now);
        loadingStageView.showTutorialTime(remainingMillis);
        if (remainingMillis == 0) finishTutorial();
    }

    private void finishTutorial() {
        Runnable complete = onTutorialFinished;
        onTutorialFinished = null;
        complete.run();
    }

    @Override
    public void deactivate() {
        onTutorialFinished = null;
    }
}
