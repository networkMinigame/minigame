package networkgame.game.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.awt.geom.Rectangle2D;
import java.util.List;
import networkgame.protocol.Direction;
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

    @Test
    @DisplayName("발 y 순서와 달라도 깊이 y가 작은 승객부터 그린다")
    void drawsBackToFrontByDepthNotFoot() {
        // given
        Passenger rackPassenger = passengerAt(0, 300, 140, 640);
        Passenger aislePassenger = passengerAt(1, 300, 600, 600);

        // when
        List<Passenger> drawOrder = TrainPerspective.backToFront(List.of(rackPassenger, aislePassenger));

        // then
        assertThat(drawOrder).containsExactly(aislePassenger, rackPassenger);
    }

    @Test
    @DisplayName("승객 그림 크기는 발 y가 아니라 깊이 y로 정한다")
    void sizesPassengerByDepth() {
        // given
        TrainCarriage.FootPosition rackFoot = new TrainCarriage.FootPosition(300, 140);
        double rackDepthY = 640;

        // when
        Rectangle2D bounds = TrainPerspective.passengerBounds(rackFoot, rackDepthY);

        // then
        assertThat(bounds.getWidth()).isEqualTo(TrainPerspective.passengerSizeAt(rackDepthY));
    }

    @Test
    @DisplayName("승객 그림은 발밑 가운데가 발 좌표에 오도록 놓는다")
    void placesPassengerSpriteOnFoot() {
        // given
        TrainCarriage.FootPosition rackFoot = new TrainCarriage.FootPosition(300, 140);
        double rackDepthY = 640;

        // when
        Rectangle2D bounds = TrainPerspective.passengerBounds(rackFoot, rackDepthY);

        // then
        assertThat(List.of(bounds.getCenterX(), bounds.getMaxY())).containsExactly(300.0, 140.0);
    }

    private static Passenger passengerAt(int id, double footX, double footY, double depthY) {
        return new Passenger(id, 0, new TrainCarriage.FootPosition(footX, footY), depthY, Direction.RIGHT);
    }
}
