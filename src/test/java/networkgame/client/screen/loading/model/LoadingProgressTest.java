package networkgame.client.screen.loading.model;

import static networkgame.protocol.LoadingTiming.MIN_LOADING_MILLIS;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoadingProgressTest {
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
