package networkgame.client.screen.dodge.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.data.Offset.offset;

import networkgame.game.dodge.DodgeArena;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DodgeViewportTest {
    @ParameterizedTest
    @CsvSource({"1000, 650", "650, 950", "1500, 500"})
    @DisplayName("가로 세로 넓은 창에서 배경 비율을 유지하며 전체 이미지를 표시한다")
    void fitsBackgroundInsideWindow(int width, int height) {
        // given
        int imageWidth = 1672;
        int imageHeight = 941;

        // when
        DodgeViewport viewport = DodgeViewport.fitToWindow(width, height, imageWidth, imageHeight);

        // then
        assertThat(viewport.backgroundX()).isGreaterThanOrEqualTo(0);
        assertThat(viewport.backgroundY()).isGreaterThanOrEqualTo(0);
        assertThat(viewport.backgroundX() + viewport.backgroundWidth()).isLessThanOrEqualTo(width);
        assertThat(viewport.backgroundY() + viewport.backgroundHeight()).isLessThanOrEqualTo(height);
        assertThat(viewport.backgroundWidth() / viewport.backgroundHeight())
                .isCloseTo((double) imageWidth / imageHeight, offset(0.000001));
    }

    @ParameterizedTest
    @CsvSource({"1000, 650", "650, 950", "1500, 500"})
    @DisplayName("정사각형 경기 영역 전체를 배경 안쪽 중앙에 배치한다")
    void fitsArenaInsideBackground(int width, int height) {
        // given
        int gridSize = DodgeArena.GRID_SIZE;

        // when
        DodgeViewport viewport = DodgeViewport.fitToWindow(width, height, 1672, 941);

        // then
        assertThat(viewport.toScreenX(0)).isGreaterThan(viewport.backgroundX());
        assertThat(viewport.toScreenY(0)).isGreaterThan(viewport.backgroundY());
        assertThat(viewport.toScreenX(gridSize)).isLessThan(viewport.backgroundX() + viewport.backgroundWidth());
        assertThat(viewport.toScreenY(gridSize)).isLessThan(viewport.backgroundY() + viewport.backgroundHeight());
        assertThat(viewport.toScreenX(gridSize / 2.0)).isCloseTo(width / 2.0, offset(0.000001));
        assertThat(viewport.toScreenY(gridSize / 2.0)).isCloseTo(height / 2.0, offset(0.000001));
        assertThat(viewport.toScreenX(gridSize) - viewport.toScreenX(0))
                .isCloseTo(viewport.toScreenY(gridSize) - viewport.toScreenY(0), offset(0.000001));
    }

    @Test
    @DisplayName("서버의 논리 시작 좌표를 화면 좌표로 변환한다")
    void convertsStartingPositionToScreen() {
        // given
        DodgeViewport viewport = DodgeViewport.fitToWindow(1000, 600, 1000, 600);

        // when
        double screenX = viewport.toScreenX(1.5);
        double screenY = viewport.toScreenY(1.5);

        // then
        assertThat(screenX).isEqualTo(404);
        assertThat(screenY).isEqualTo(204);
    }

    @ParameterizedTest
    @CsvSource({"0, 600, 1000, 600", "1000, 0, 1000, 600", "1000, 600, 0, 600", "1000, 600, 1000, -1"})
    @DisplayName("좌표 계산이 불가능한 창이나 이미지 크기는 거부한다")
    void rejectsNonPositiveDimensions(int width, int height, int imageWidth, int imageHeight) {
        // given: 창과 이미지 크기는 테스트 인자로 전달한다.

        // when
        Throwable failure = catchThrowable(() -> DodgeViewport.fitToWindow(width, height, imageWidth, imageHeight));

        // then
        assertThat(failure).isInstanceOf(IllegalArgumentException.class);
    }
}
