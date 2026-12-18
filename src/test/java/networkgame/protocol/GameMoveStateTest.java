package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;
import networkgame.util.MessageLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.event.Level;
import tools.jackson.core.JacksonException;

class GameMoveStateTest {
    @Test
    @DisplayName("참가자 ID별 위치, 방향, 목숨과 무적 여부를 JSON 한 줄로 왕복한다")
    void roundTripsGameMoveState() {
        // given
        ServerMsg.GameMoveState serverMsg = new ServerMsg.GameMoveState(List.of(
                new GamePlayerState(7, 1.5, 2.5, Direction.RIGHT, 2, true),
                new GamePlayerState(3, 3.5, 1.5, Direction.UP)));

        // when
        String line = MessageCodec.encode(serverMsg);
        ServerMsg decoded = MessageCodec.decodeServer(line);

        // then
        assertThat(line)
                .isEqualTo("{\"type\":\"GAME_MOVE_STATE\",\"players\":["
                        + "{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":\"RIGHT\",\"lives\":2,\"invulnerable\":true},"
                        + "{\"id\":3,\"x\":3.5,\"y\":1.5,\"direction\":\"UP\",\"lives\":0,\"invulnerable\":false}]}");
        assertThat(line).doesNotContain("\n", "\r");
        assertThat(decoded).isEqualTo(serverMsg);
    }

    @Test
    @DisplayName("빈 경기 참가자 목록도 메시지로 왕복한다")
    void roundTripsEmptyPlayers() {
        // given
        ServerMsg.GameMoveState serverMsg = new ServerMsg.GameMoveState(List.of());

        // when
        ServerMsg decoded = MessageCodec.decodeServer(MessageCodec.encode(serverMsg));

        // then
        assertThat(decoded).isEqualTo(serverMsg);
    }

    @Test
    @DisplayName("원본 목록이 바뀌어도 이미 만든 경기 상태 메시지는 유지된다")
    void snapshotsPlayers() {
        // given
        GamePlayerState player = new GamePlayerState(7, 1.5, 2.5, Direction.RIGHT);
        List<GamePlayerState> players = new ArrayList<>(List.of(player));
        ServerMsg.GameMoveState serverMsg = new ServerMsg.GameMoveState(players);

        // when
        players.clear();

        // then
        assertThat(serverMsg.players()).containsExactly(player);
    }

    @Test
    @DisplayName("반복 전송할 경기 위치 메시지는 TRACE 레벨을 사용한다")
    void logsMovementStateAtTraceLevel() {
        // given
        ServerMsg.GameMoveState serverMsg = new ServerMsg.GameMoveState(List.of());

        // when
        Level level = MessageLog.logLevelFor(serverMsg);

        // then
        assertThat(level).isEqualTo(Level.TRACE);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"type\":\"GAME_MOVE_STATE\"}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":null}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[null]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"lives\":3,\"invulnerable\":false}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":null,\"lives\":3,\"invulnerable\":false}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":\"NORTH\",\"lives\":3,\"invulnerable\":false}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":null,\"y\":2.5,\"direction\":\"RIGHT\",\"lives\":3,\"invulnerable\":false}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":\"RIGHT\",\"lives\":3}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":\"RIGHT\",\"invulnerable\":false}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":\"RIGHT\",\"lives\":null,\"invulnerable\":false}]}",
                "{\"type\":\"GAME_MOVE_STATE\",\"players\":[{\"id\":7,\"x\":1.5,\"y\":2.5,\"direction\":\"RIGHT\",\"lives\":3,\"invulnerable\":null}]}"
            })
    @DisplayName("목록, 좌표, 방향, 목숨, 무적 여부가 누락되거나 잘못된 메시지는 변환 예외로 거부한다")
    void rejectsMalformedGameMoveState(String line) {
        // when
        Throwable failure = catchThrowable(() -> MessageCodec.decodeServer(line));

        // then
        assertThat(failure).isInstanceOf(JacksonException.class);
    }
}
