package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainCountTest {
    @Test
    @DisplayName("TRAIN_COUNT는 플레이어 ID 없이 센 수만 담아 왕복한다")
    void roundTripsCount() {
        // given
        ClientMsg.TrainCount count = new ClientMsg.TrainCount(17);

        // when
        String line = MessageCodec.encode(count);

        // then
        assertThat(line).isEqualTo("{\"type\":\"TRAIN_COUNT\",\"count\":17}");
        assertThat(MessageCodec.decodeClient(line)).isEqualTo(count);
    }
}
