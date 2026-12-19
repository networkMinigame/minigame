package networkgame.client.screen.loading.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoadingBackgroundLayoutTest {
    private static final int IMAGE_WIDTH = 1920;
    private static final int IMAGE_HEIGHT = 1080;

    @ParameterizedTest
    @CsvSource({"1280, 720", "1000, 900", "1600, 600"})
    @DisplayName("창 비율과 관계없이 배경 전체를 창 안 가운데에 표시한다")
    void fitsWholeBackgroundInCenter(int windowWidth, int windowHeight) {
        // when
        LoadingBackgroundLayout layout =
                LoadingBackgroundLayout.fitToWindow(windowWidth, windowHeight, IMAGE_WIDTH, IMAGE_HEIGHT);

        // then
        assertThat(layout.x()).isBetween(0, windowWidth - layout.width());
        assertThat(layout.y()).isBetween(0, windowHeight - layout.height());
        assertThat(Math.abs(layout.x() * 2 + layout.width() - windowWidth)).isLessThanOrEqualTo(1);
        assertThat(Math.abs(layout.y() * 2 + layout.height() - windowHeight)).isLessThanOrEqualTo(1);
        assertThat(layout.width() == windowWidth || layout.height() == windowHeight)
                .isTrue();
    }

    @Test
    @DisplayName("창보다 넓은 쪽을 맞추고 남는 위아래를 같은 폭으로 비운다")
    void lettersBoxesTallWindow() {
        // when
        LoadingBackgroundLayout layout = LoadingBackgroundLayout.fitToWindow(960, 900, IMAGE_WIDTH, IMAGE_HEIGHT);

        // then
        assertThat(layout).isEqualTo(new LoadingBackgroundLayout(0, 180, 960, 540));
    }

    @Test
    @DisplayName("크기가 0 이하이면 계산하지 않는다")
    void rejectsNonPositiveSize() {
        // when
        Throwable thrown = catchThrowable(() -> LoadingBackgroundLayout.fitToWindow(0, 720, IMAGE_WIDTH, IMAGE_HEIGHT));

        // then
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }
}
