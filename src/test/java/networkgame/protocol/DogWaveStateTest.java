package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import networkgame.util.MessageLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.event.Level;

class DogWaveStateTest {
    @Test
    @DisplayName("돌진 중인 웨이브와 새 예고를 한 줄로 함께 전송한다")
    void roundTripsOverlappingWaves() {
        // given
        ServerMsg.DogWaveState state = new ServerMsg.DogWaveState(List.of(
                new DogState(4, Direction.LEFT, 1, DogState.Phase.CHARGING, 2.25, 1.5),
                new DogState(5, Direction.LEFT, 3, DogState.Phase.CHARGING, 2.25, 3.5),
                new DogState(6, Direction.DOWN, 2, DogState.Phase.WARNING, 2.5, 0),
                new DogState(7, Direction.DOWN, 0, DogState.Phase.WARNING, 0.5, 0)));

        // when
        String line = MessageCodec.encode(state);
        ServerMsg decoded = MessageCodec.decodeServer(line);

        // then
        assertThat(line).contains("\"type\":\"DOG_WAVE_STATE\"").doesNotContain("\n", "\r");
        assertThat(decoded).isEqualTo(state);
    }

    @Test
    @DisplayName("마지막 강아지를 지우는 빈 목록도 왕복한다")
    void roundTripsEmptyWave() {
        // given
        ServerMsg.DogWaveState state = new ServerMsg.DogWaveState(List.of());

        // when
        String line = MessageCodec.encode(state);
        ServerMsg decoded = MessageCodec.decodeServer(line);

        // then
        assertThat(line).isEqualTo("{\"type\":\"DOG_WAVE_STATE\",\"dogs\":[]}");
        assertThat(decoded).isEqualTo(state);
    }

    @Test
    @DisplayName("전송 대기 중 원본 목록을 비워도 예고가 유지된다")
    void snapshotsDogs() {
        // given
        DogState warning = new DogState(0, Direction.RIGHT, 1, DogState.Phase.WARNING, 0, 1.5);
        List<DogState> dogs = new ArrayList<>(List.of(warning));
        ServerMsg.DogWaveState state = new ServerMsg.DogWaveState(dogs);

        // when
        dogs.clear();

        // then
        assertThat(state.dogs()).containsExactly(warning);
    }

    @Test
    @DisplayName("반복 전송하는 웨이브 상태는 TRACE로 기록한다")
    void logsAtTrace() {
        // given
        ServerMsg.DogWaveState state = new ServerMsg.DogWaveState(List.of());

        // when
        Level level = MessageLog.logLevelFor(state);

        // then
        assertThat(level).isEqualTo(Level.TRACE);
    }
}
