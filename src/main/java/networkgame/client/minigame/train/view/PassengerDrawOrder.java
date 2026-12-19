package networkgame.client.minigame.train.view;

import java.util.Comparator;
import java.util.List;
import networkgame.protocol.PassengerState;

/** 안쪽 승객을 먼저 그려야 앞 승객에게 가려진다. 안쪽인지는 발 y가 아니라 깊이 y로 정한다. */
final class PassengerDrawOrder {
    private PassengerDrawOrder() {}

    static List<PassengerState> backToFront(List<PassengerState> passengers) {
        return passengers.stream()
                .sorted(Comparator.comparingDouble(PassengerState::depthY))
                .toList();
    }
}
