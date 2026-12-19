package networkgame.game.train.carriage;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainCarriageTest {

    @Test
    @DisplayName("공중 구간 끝에 뜬 승객 그림은 창가 구간 끝의 승객 그림과 겹치지 않는다")
    void airPassengersDoNotOverlapWindowPassengers() {
        // given: 공중은 가장 낮게 떠 창가 승객과 세로로 가장 많이 겹치는 높이로 둔다.
        List<Rectangle2D> airBounds = spanEdgeBounds(TrainCarriage.AIR_AREA, TrainCarriage.AIR_AREA.maxFootY());
        List<Rectangle2D> windowBounds =
                spanEdgeBounds(TrainCarriage.WINDOW_AREA, TrainCarriage.WINDOW_AREA.maxFootY());

        // when
        List<Rectangle2D> overlappingAirBounds = airBounds.stream()
                .filter(air -> windowBounds.stream().anyMatch(air::intersects))
                .toList();

        // then
        assertThat(overlappingAirBounds).isEmpty();
    }

    // 두 영역 그림이 가장 가까워지는 곳은 구간의 양 끝이다.
    private static List<Rectangle2D> spanEdgeBounds(PlaceArea area, double footY) {
        double depthY = area.depthYOfFootY().applyAsDouble(footY);
        return area.xSpans().stream()
                .flatMap(span -> Stream.of(span.minX(), span.maxX()))
                .map(footX -> TrainPerspective.passengerBounds(new TrainCarriage.FootPosition(footX, footY), depthY))
                .toList();
    }
}
