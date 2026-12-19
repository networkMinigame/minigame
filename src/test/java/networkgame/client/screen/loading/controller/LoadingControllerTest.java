package networkgame.client.screen.loading.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import networkgame.client.screen.loading.view.TutorialView;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoadingControllerTest {
    private static final long COUNTDOWN_END_MILLIS =
            LoadingTiming.MIN_LOADING_MILLIS + LoadingTiming.TUTORIAL_DISPLAY_MILLIS;
    private final AtomicLong clock = new AtomicLong();
    private final AtomicInteger acknowledgements = new AtomicInteger();

    @Test
    @DisplayName("로딩 표시가 끝나면 튜토리얼을 5초 카운트다운으로 연다")
    void showsTutorialAfterLoading() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            LoadingController screen = preparedScreen();
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS - 1);
            boolean visibleBeforeLoadingEnded = visibleTutorial(screen).isPresent();

            // when
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS);

            // then
            assertThat(visibleBeforeLoadingEnded).isFalse();
            assertThat(countdownText(screen)).isEqualTo("경기 시작까지 5초");
        });
    }

    @Test
    @DisplayName("카운트다운이 끝나기 전에는 준비 완료를 보내지 않는다")
    void waitsForCountdownBeforeAcknowledging() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            LoadingController screen = screenShowingTutorial();

            // when
            frameAt(screen, COUNTDOWN_END_MILLIS - 1);

            // then
            assertThat(acknowledgements.get()).isZero();
        });
    }

    @Test
    @DisplayName("카운트다운이 끝나면 준비 완료를 한 번 보내고 다른 참가자를 기다린다")
    void acknowledgesOnlyOnceWhenCountdownEnds() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            LoadingController screen = screenShowingTutorial();

            // when
            frameAt(screen, COUNTDOWN_END_MILLIS);
            frameAt(screen, COUNTDOWN_END_MILLIS + 1);

            // then
            assertThat(acknowledgements.get()).isEqualTo(1);
            assertThat(countdownText(screen)).isEqualTo("다른 참가자 준비 대기 중");
        });
    }

    @Test
    @DisplayName("튜토리얼 중 로딩이 취소되면 이전 회차의 준비 완료를 보내지 않는다")
    void doesNotAcknowledgeCancelledTutorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            LoadingController screen = screenShowingTutorial();

            // when
            screen.deactivate();
            frameAt(screen, COUNTDOWN_END_MILLIS);

            // then
            assertThat(acknowledgements.get()).isZero();
        });
    }

    private LoadingController screenShowingTutorial() {
        LoadingController screen = preparedScreen();
        frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS);
        return screen;
    }

    private static Optional<TutorialView> visibleTutorial(LoadingController screen) {
        return Arrays.stream(screen.view().getComponents())
                .filter(TutorialView.class::isInstance)
                .map(TutorialView.class::cast)
                .filter(TutorialView::isVisible)
                .findFirst();
    }

    private static String countdownText(LoadingController screen) {
        return Arrays.stream(visibleTutorial(screen).orElseThrow().getComponents())
                .filter(JLabel.class::isInstance)
                .map(JLabel.class::cast)
                .findFirst()
                .orElseThrow()
                .getText();
    }

    private LoadingController preparedScreen() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        LoadingController screen = new LoadingController(image, Map.of(MiniGameType.TRAIN, image), clock::get);
        screen.showTutorialWhenLoaded(MiniGameType.TRAIN, acknowledgements::incrementAndGet);
        return screen;
    }

    private void frameAt(LoadingController screen, long millis) {
        clock.set(TimeUnit.MILLISECONDS.toNanos(millis));
        screen.updateFrame(Set.of());
    }
}
