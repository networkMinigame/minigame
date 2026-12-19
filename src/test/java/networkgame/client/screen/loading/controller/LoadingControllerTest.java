package networkgame.client.screen.loading.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import networkgame.protocol.LoadingTiming;
import networkgame.protocol.MiniGameType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoadingControllerTest {
    private final AtomicLong clock = new AtomicLong();
    private final AtomicInteger acknowledgements = new AtomicInteger();

    @Test
    @DisplayName("로딩이 끝난 뒤 튜토리얼을 5초간 표시하고 준비 완료를 한 번만 보낸다")
    void acknowledgesOnceAfterCountdown() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            LoadingController screen = preparedScreen();
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS - 1);

            // when
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS);
            JPanel tutorial = (JPanel) screen.view().getComponent(1);
            JLabel countdown = (JLabel) tutorial.getComponent(0);

            // then
            assertThat(tutorial.isVisible()).isTrue();
            assertThat(countdown.getText()).isEqualTo("경기 시작까지 5초");

            // when
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS + LoadingTiming.TUTORIAL_DISPLAY_MILLIS - 1);

            // then
            assertThat(acknowledgements.get()).isZero();

            // when
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS + LoadingTiming.TUTORIAL_DISPLAY_MILLIS);
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS + LoadingTiming.TUTORIAL_DISPLAY_MILLIS + 1);

            // then
            assertThat(acknowledgements.get()).isEqualTo(1);
            assertThat(countdown.getText()).isEqualTo("다른 참가자 준비 대기 중");
        });
    }

    @Test
    @DisplayName("튜토리얼 중 로딩이 취소되면 이전 회차의 준비 완료를 보내지 않는다")
    void doesNotAcknowledgeCancelledTutorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // given
            LoadingController screen = preparedScreen();
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS);

            // when
            screen.deactivate();
            frameAt(screen, LoadingTiming.MIN_LOADING_MILLIS + LoadingTiming.TUTORIAL_DISPLAY_MILLIS);

            // then
            assertThat(acknowledgements.get()).isZero();
        });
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
