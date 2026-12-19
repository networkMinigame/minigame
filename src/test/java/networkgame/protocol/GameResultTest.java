package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameResultTest {
    @Test
    @DisplayName("미니게임 종류와 참가자별 공동 순위를 GAME_RESULT JSON으로 왕복한다")
    void roundTripsGameResult() {
        // given
        ServerMsg.GameResult result = new ServerMsg.GameResult(
                MiniGameType.DODGE, List.of(new GameStanding(2, "모카", 0, 2), new GameStanding(7, "구름", 1, 2)));

        // when
        String line = MessageCodec.encode(result);

        // then
        assertThat(line).contains("\"type\":\"GAME_RESULT\"").doesNotContain("\n", "\r");
        assertThat(MessageCodec.decodeServer(line)).isEqualTo(result);
    }
}
