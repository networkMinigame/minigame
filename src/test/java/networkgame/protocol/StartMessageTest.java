package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;

class StartMessageTest {
    @Test
    @DisplayName("원본 목록을 바꿔도 START의 참가자 배치는 유지된다")
    void copiesStartingPlayers() {
        // given
        List<GamePlayerInfo> players = new ArrayList<>(
                List.of(new GamePlayerInfo(0, "모카", 2, 1.5, 1.5), new GamePlayerInfo(3, "구름", 1, 3.5, 3.5)));
        ServerMsg.Start start = new ServerMsg.Start(players);

        // when
        players.clear();

        // then
        assertThat(start.players())
                .containsExactly(new GamePlayerInfo(0, "모카", 2, 1.5, 1.5), new GamePlayerInfo(3, "구름", 1, 3.5, 3.5));
    }

    @Test
    @DisplayName("참가자 목록이 없는 START는 거부한다")
    void rejectsMissingPlayers() {
        // given
        String line = "{\"type\":\"START\"}";

        // when
        Throwable thrown = catchThrowable(() -> MessageCodec.decodeServer(line));

        // then
        assertThat(thrown).isInstanceOf(JacksonException.class);
    }

    @Test
    @DisplayName("참가자의 경기 좌표가 누락된 START는 거부한다")
    void rejectsMissingStartingCoordinate() {
        // given
        String line = "{\"type\":\"START\",\"players\":[{\"id\":0,\"name\":\"모카\",\"character\":0,\"x\":1.5}]}";

        // when
        Throwable thrown = catchThrowable(() -> MessageCodec.decodeServer(line));

        // then
        assertThat(thrown).isInstanceOf(JacksonException.class);
    }
}
