package networkgame.client.screen.loading.view;

import java.awt.CardLayout;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;

public final class LoadingStageView extends JPanel {
    private static final String LOADING = "loading";
    private static final String TUTORIAL = "tutorial";
    private final LoadingView loading;
    private TutorialView tutorial;

    public LoadingStageView(BufferedImage background) {
        super(new CardLayout());
        loading = new LoadingView(background);
        add(loading, LOADING);
    }

    public void showLoadingProgress(double progress) {
        loading.setProgress(progress);
    }

    public void showTutorial(BufferedImage image) {
        tutorial = new TutorialView(image);
        add(tutorial, TUTORIAL);
        ((CardLayout) getLayout()).show(this, TUTORIAL);
    }

    public void showTutorialTime(long remainingMillis) {
        tutorial.showRemainingTime(remainingMillis);
    }
}
