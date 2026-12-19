package networkgame.client.minigame.train.view;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import networkgame.protocol.Direction;
import networkgame.protocol.PassengerState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PassengerDrawOrderTest {
    @Test
    @DisplayName("발 y 순서와 달라도 깊이 y가 작은 승객부터 그린다")
    void drawsBackToFrontByDepthNotFoot() {
        // given
        PassengerState rackPassenger = new PassengerState(0, 0, 300, 140, 640, Direction.RIGHT);
        PassengerState floorPassenger = new PassengerState(1, 0, 300, 600, 600, Direction.RIGHT);

        // when
        List<PassengerState> drawOrder = PassengerDrawOrder.backToFront(List.of(rackPassenger, floorPassenger));

        // then
        assertThat(drawOrder).containsExactly(floorPassenger, rackPassenger);
    }
}
