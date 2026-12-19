package networkgame.server.game;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import java.util.List;
import networkgame.protocol.Direction;
import networkgame.protocol.PlayerInfo;
import networkgame.server.LogCapture;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameManagerLoggingTest {
    @AutoClose
    private final LogCapture logCapture = new LogCapture(GameManager.class, Level.INFO);

    @Test
    @DisplayName("경기 로딩 승인 로그에 요청자와 고른 종류, 참가자별 배정 결과를 기록한다")
    void logsStartingPositions() {
        // given
        GameManager manager = new GameManager(FixedIndexRandom.pickingDodge());
        List<PlayerInfo> players = List.of(
                new PlayerInfo(0, "모카", 0, 836, 470, Direction.DOWN),
                new PlayerInfo(1, "구름", 1, 836, 470, Direction.DOWN));

        // when
        manager.tryStartGame(100, players, List.of(100L, 200L), 0);

        // then
        assertThat(logCapture.events()).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage())
                    .contains(
                            "경기 로딩 승인 sessionId=100",
                            "source=HOST",
                            "loadingId=1",
                            "gameType=DODGE",
                            "id=0, name=모카, character=0, x=1.5, y=1.5",
                            "id=1, name=구름, character=1, x=3.5, y=3.5");
        });
    }
}
