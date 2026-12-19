package networkgame.client.screen.loading.view;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoadingBarLayoutTest {
    @ParameterizedTest
    @CsvSource({"0, 0", "0.5, 699", "1, 1398"})
    @DisplayName("원본 배경에서 채움은 빈 칸 안쪽 4px에서 시작해 오른쪽으로 늘어난다")
    void fillsInsideTrack(double progress, double expectedFillWidth) {
        // given
        LoadingBackgroundLayout background = new LoadingBackgroundLayout(0, 0, 1920, 1080);

        // when
        LoadingBarLayout bar = LoadingBarLayout.fitToBackground(background, progress);

        // then
        assertThat(bar.borderBounds()).isEqualTo(new LoadingBarLayout.Bounds(255, 981, 1410, 33));
        assertThat(bar.trackBounds()).isEqualTo(new LoadingBarLayout.Bounds(257, 983, 1406, 29));
        assertThat(bar.fillBounds()).isEqualTo(new LoadingBarLayout.Bounds(261, 987, expectedFillWidth, 21));
    }

    @Test
    @DisplayName("배경을 절반으로 줄이면 창 위쪽 여백만큼 막대를 내리고 안쪽 여백도 절반으로 줄인다")
    void scalesBarWithCenteredBackground() {
        // given
        LoadingBackgroundLayout background = LoadingBackgroundLayout.fitToWindow(960, 900, 1920, 1080);

        // when
        LoadingBarLayout bar = LoadingBarLayout.fitToBackground(background, 1.0);

        // then
        assertThat(bar.borderBounds()).isEqualTo(new LoadingBarLayout.Bounds(127.5, 670.5, 705, 16.5));
        assertThat(bar.trackBounds()).isEqualTo(new LoadingBarLayout.Bounds(128.5, 671.5, 703, 14.5));
        assertThat(bar.fillBounds()).isEqualTo(new LoadingBarLayout.Bounds(130.5, 673.5, 699, 10.5));
    }
}
