package networkgame.client.screen.loading.controller;

import java.awt.CardLayout;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import javax.swing.JComponent;
import javax.swing.JPanel;
import networkgame.client.controller.ScreenController;
import networkgame.client.screen.loading.model.LoadingProgress;
import networkgame.client.screen.loading.view.LoadingView;
import networkgame.client.screen.loading.view.TutorialView;
import networkgame.protocol.Direction;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import networkgame.protocol.ServerMsg;

/** 로딩 진행 표시와 튜토리얼 카운트다운을 공용 프레임 타이머로 갱신한다. */
public final class LoadingController implements ScreenController {
    private static final String LOADING_CARD = "loading";
    private static final String TUTORIAL_CARD = "tutorial";
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final LoadingView loadingView;
    private final Map<MiniGameType, BufferedImage> tutorials;
    private final LongSupplier nowNanos;
    private final long loadingStartedNanos;
    private TutorialView tutorial;
    private Runnable onTutorialFinished;
    private Long tutorialStartedNanos;

    public LoadingController(
            BufferedImage loadingBackground, Map<MiniGameType, BufferedImage> tutorials, LongSupplier nowNanos) {
        this.tutorials = Map.copyOf(tutorials);
        this.nowNanos = nowNanos;
        loadingStartedNanos = nowNanos.getAsLong();
        loadingView = new LoadingView(loadingBackground);
        content.add(loadingView, LOADING_CARD);
    }

    public void showTutorialWhenLoaded(MiniGameType gameType, Runnable onTutorialFinished) {
        tutorial = new TutorialView(tutorials.get(gameType));
        content.add(tutorial, TUTORIAL_CARD);
        this.onTutorialFinished = onTutorialFinished;
    }

    @Override
    public JComponent view() {
        return content;
    }

    @Override
    public String windowTitle() {
        return "미니게임 · 로딩";
    }

    @Override
    public void handleServerMessage(ServerMsg serverMsg) {}

    @Override
    public void updateFrame(Set<Direction> pressed) {
        long now = nowNanos.getAsLong();
        if (tutorialStartedNanos != null) {
            updateCountdown(now);
            return;
        }
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(now - loadingStartedNanos);
        loadingView.setProgress(LoadingProgress.fractionAt(elapsedMillis));
        if (onTutorialFinished != null && elapsedMillis >= LoadingTiming.MIN_LOADING_MILLIS) {
            tutorialStartedNanos = now;
            cards.show(content, TUTORIAL_CARD);
        }
    }

    private void updateCountdown(long now) {
        if (onTutorialFinished == null) return;
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(now - tutorialStartedNanos);
        long remainingMillis = Math.max(0, LoadingTiming.TUTORIAL_DISPLAY_MILLIS - elapsedMillis);
        tutorial.showRemainingTime(remainingMillis);
        if (remainingMillis == 0) {
            Runnable complete = onTutorialFinished;
            onTutorialFinished = null;
            complete.run();
        }
    }

    @Override
    public void deactivate() {
        onTutorialFinished = null;
    }
}
