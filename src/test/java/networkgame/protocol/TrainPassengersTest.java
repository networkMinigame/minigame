package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainPassengersTest {
    private static final PassengerState SEATED = new PassengerState(0, 2, 665, 495, 585, Direction.RIGHT);
    private static final PassengerState STANDING = new PassengerState(1, 0, 900, 610, 610, Direction.LEFT);

    @Test
    @DisplayName("참가자별 승객 배치를 한 줄로 보내고 같은 값으로 받는다")
    void roundTripsPlayerPassengers() {
        // given
        ServerMsg.TrainPassengers trainPassengers = new ServerMsg.TrainPassengers(List.of(
                new PlayerPassengers(3, List.of(SEATED, STANDING)), new PlayerPassengers(8, List.of(STANDING))));

        // when
        String line = MessageCodec.encode(trainPassengers);
        ServerMsg decoded = MessageCodec.decodeServer(line);

        // then
        assertThat(line).contains("\"type\":\"TRAIN_PASSENGERS\"").doesNotContain("\n", "\r");
        assertThat(decoded).isEqualTo(trainPassengers);
    }

    @Test
    @DisplayName("전송 대기 중 원본 승객 목록을 비워도 보낼 승객은 그대로다")
    void snapshotsPassengers() {
        // given
        List<PassengerState> passengers = new ArrayList<>(List.of(SEATED));
        PlayerPassengers playerPassengers = new PlayerPassengers(3, passengers);

        // when
        passengers.clear();

        // then
        assertThat(playerPassengers.passengers()).containsExactly(SEATED);
    }
}
