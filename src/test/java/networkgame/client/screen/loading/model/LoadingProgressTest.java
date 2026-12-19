package networkgame.client.screen.loading.model;

import static networkgame.protocol.LoadingTiming.MIN_LOADING_MILLIS;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoadingProgressTest {
    @Test
    @DisplayName("튜토리얼을 실제로 열 때부터 5초를 재고 0에서 멈춘다")
    void countsDownFromActualTutorialStart() {
        // given
        LoadingProgress progress = new LoadingProgress(0);
        long openedAt = TimeUnit.MILLISECONDS.toNanos(MIN_LOADING_MILLIS + 500);
        progress.startTutorial(openedAt);

        // when
        long initial = progress.tutorialRemainingMillis(openedAt);
        long beforeDeadline = progress.tutorialRemainingMillis(openedAt + TimeUnit.MILLISECONDS.toNanos(4_999));
        long atDeadline = progress.tutorialRemainingMillis(openedAt + TimeUnit.MILLISECONDS.toNanos(5_000));
        long afterDeadline = progress.tutorialRemainingMillis(openedAt + TimeUnit.MILLISECONDS.toNanos(5_001));

        // then
        assertThat(initial).isEqualTo(5_000);
        assertThat(beforeDeadline).isEqualTo(1);
        assertThat(atDeadline).isZero();
        assertThat(afterDeadline).isZero();
    }

    @Test
    @DisplayName("경과 시간에 비례해 차오르고 최소 로딩 시간 이후에는 가득 찬 상태를 유지한다")
    void fillsOverMinimumLoadingTimeAndStaysFull() {
        // given
        long halfwayMillis = MIN_LOADING_MILLIS / 2;

        // when
        double atStart = LoadingProgress.fractionAt(0);
        double atHalfway = LoadingProgress.fractionAt(halfwayMillis);
        double atCompletion = LoadingProgress.fractionAt(MIN_LOADING_MILLIS);
        double whileWaitingForStart = LoadingProgress.fractionAt(MIN_LOADING_MILLIS + 1);

        // then
        assertThat(atStart).isZero();
        assertThat(atHalfway).isEqualTo(0.5);
        assertThat(atCompletion).isEqualTo(1.0);
        assertThat(whileWaitingForStart).isEqualTo(1.0);
    }
}
