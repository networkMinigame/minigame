package networkgame.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;

class GameMoveInputTest {
    @Test
    @DisplayName("경기 방향 입력은 좌표나 ID 없이 정해 둔 JSON으로 왕복한다")
    void roundTripsSingleDirection() {
        // given
        ClientMsg.GameMoveInput gameMoveInput = new ClientMsg.GameMoveInput(Set.of(Direction.RIGHT));

        // when
        String line = MessageCodec.encode(gameMoveInput);
        ClientMsg decoded = MessageCodec.decodeClient(line);

        // then
        assertThat(line).isEqualTo("{\"type\":\"GAME_MOVE_INPUT\",\"pressedDirections\":[\"RIGHT\"]}");
        assertThat(decoded).isEqualTo(gameMoveInput);
    }

    @Test
    @DisplayName("대각선 입력은 누른 두 방향을 모두 유지한다")
    void roundTripsDiagonalDirections() {
        // given
        ClientMsg.GameMoveInput gameMoveInput = new ClientMsg.GameMoveInput(Set.of(Direction.UP, Direction.RIGHT));

        // when
        ClientMsg decoded = MessageCodec.decodeClient(MessageCodec.encode(gameMoveInput));

        // then
        assertThat(decoded).isEqualTo(gameMoveInput);
    }

    @Test
    @DisplayName("모든 키를 놓은 입력은 빈 방향 배열로 왕복한다")
    void roundTripsReleasedKeys() {
        // given
        ClientMsg.GameMoveInput gameMoveInput = new ClientMsg.GameMoveInput(Set.of());

        // when
        String line = MessageCodec.encode(gameMoveInput);
        ClientMsg decoded = MessageCodec.decodeClient(line);

        // then
        assertThat(line).isEqualTo("{\"type\":\"GAME_MOVE_INPUT\",\"pressedDirections\":[]}");
        assertThat(decoded).isEqualTo(gameMoveInput);
    }

    @Test
    @DisplayName("메시지를 만든 뒤 원래 키 집합이 바뀌어도 전송할 입력은 유지된다")
    void snapshotsPressedDirections() {
        // given
        Set<Direction> pressedDirections = EnumSet.of(Direction.LEFT);
        ClientMsg.GameMoveInput gameMoveInput = new ClientMsg.GameMoveInput(pressedDirections);

        // when
        pressedDirections.clear();

        // then
        assertThat(gameMoveInput.pressedDirections()).containsExactly(Direction.LEFT);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"type\":\"GAME_MOVE_INPUT\"}",
                "{\"type\":\"GAME_MOVE_INPUT\",\"pressedDirections\":null}",
                "{\"type\":\"GAME_MOVE_INPUT\",\"pressedDirections\":[null]}",
                "{\"type\":\"GAME_MOVE_INPUT\",\"pressedDirections\":[\"NORTH\"]}",
                "{\"type\":\"GAME_MOVE_INPUT\",\"pressedDirections\":[],\"playerId\":1}"
            })
    @DisplayName("방향 누락 null 잘못된 방향과 임의 ID는 메시지 변환 예외로 거부한다")
    void rejectsMalformedGameMoveInput(String line) {
        // when
        Throwable failure = catchThrowable(() -> MessageCodec.decodeClient(line));

        // then
        assertThat(failure).isInstanceOf(JacksonException.class);
    }
}
