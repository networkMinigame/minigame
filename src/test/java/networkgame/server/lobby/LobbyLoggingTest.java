package networkgame.server.lobby;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import networkgame.protocol.ClientMsg;
import networkgame.server.LogCapture;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LobbyLoggingTest {
    private final Lobby lobby = new Lobby();

    @AutoClose
    private final LogCapture logCapture = new LogCapture(Lobby.class, Level.INFO);

    @Test
    @DisplayName("입장하지 않은 연결의 시작 거절 사유를 기록한다")
    void logsStartFromUnjoinedSession() {
        // when
        lobby.canRequestStart(100);

        // then
        assertThat(logCapture.events()).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage()).contains("게임 시작 거절", "sessionId=100", "reason=NOT_JOINED");
        });
    }

    @Test
    @DisplayName("인원이 부족하면 시작 거절 사유를 기록한다")
    void logsInsufficientPlayerCount() {
        // given
        lobby.join(100, new ClientMsg.Join("모카", 0));

        // when
        lobby.canRequestStart(100);

        // then
        assertThat(logCapture.events()).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage()).contains("게임 시작 거절", "sessionId=100", "reason=NOT_ENOUGH_PLAYERS");
        });
    }

    @Test
    @DisplayName("방장이 아닌 참가자의 시작 거절 사유를 기록한다")
    void logsStartFromGuest() {
        // given
        lobby.join(100, new ClientMsg.Join("모카", 0));
        lobby.join(200, new ClientMsg.Join("구름", 1));

        // when
        lobby.canRequestStart(200);

        // then
        assertThat(logCapture.events()).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage())
                    .contains("게임 시작 거절", "sessionId=200", "playerId=1", "reason=NOT_HOST");
        });
    }
}
