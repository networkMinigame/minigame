package networkgame.client.minigame.train.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrainPerspectiveTest {

    @Test
    @DisplayName("바닥 가장 안쪽 기준점에 선 승객은 가장 작게 그린다")
    void drawsBackPassengerSmallest() {
        // given
        double footY = TrainPerspective.BACK_FOOT_Y;

        // when
        double size = TrainPerspective.passengerSizeAt(footY);

        // then
        assertThat(size).isEqualTo(TrainPerspective.BACK_SIZE);
    }

    @Test
    @DisplayName("바닥 가장 앞쪽 기준점에 선 승객은 가장 크게 그린다")
    void drawsFrontPassengerLargest() {
        // given
        double footY = TrainPerspective.FRONT_FOOT_Y;

        // when
        double size = TrainPerspective.passengerSizeAt(footY);

        // then
        assertThat(size).isEqualTo(TrainPerspective.FRONT_SIZE);
    }

    @ParameterizedTest(name = "발 y {0} → {1}px")
    @CsvSource({
        "605, 121",
        "642, 129",
        "582, 115",
        "615, 123",
        "682, 139",
        "568, 112",
        "620, 124",
        "655, 133",
        "591, 117"
    })
    @DisplayName("시안의 승객 크기와 1px 안으로 맞는다")
    void matchesDesignedPassengerSizes(double footY, double designedSize) {
        // when
        double size = TrainPerspective.passengerSizeAt(footY);

        // then
        assertThat(size).isCloseTo(designedSize, within(1.0));
    }
}
