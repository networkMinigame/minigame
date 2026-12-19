package networkgame.client.screen.loading.view;

import java.awt.CardLayout;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;

public final class LoadingStageView extends JPanel {
    private static final String LOADING = "loading";
    private static final String TUTORIAL = "tutorial";
    private final LoadingView loadingView;
    private TutorialView tutorialView;

    public LoadingStageView(BufferedImage background) {
        super(new CardLayout());
        loadingView = new LoadingView(background);
        add(loadingView, LOADING);
    }

    public void showLoadingProgress(double progress) {
        loadingView.setProgress(progress);
    }

    public void showTutorial(BufferedImage image) {
        tutorialView = new TutorialView(image);
        add(tutorialView, TUTORIAL);
        ((CardLayout) getLayout()).show(this, TUTORIAL);
    }

    public void showTutorialTime(long remainingMillis) {
        tutorialView.showRemainingTime(remainingMillis);
    }
}
