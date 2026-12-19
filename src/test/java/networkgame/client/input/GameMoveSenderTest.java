package networkgame.client.input;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import networkgame.protocol.MiniGameType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GameMoveSenderTest {
    private final List<ClientMsg> sent = new ArrayList<>();
    private final GameMoveSender moves = new GameMoveSender(MiniGameType.DODGE, sent::add);

    @Test
    @DisplayName("같은 방향은 건너뛰고 입력이 바뀌어도 직전 메시지의 방향을 보존한다")
    void sendsOnlyChanges() {
        // given
        moves.activate();
        var keys = EnumSet.of(Direction.UP);

        // when
        moves.sendIfChanged(keys);
        moves.sendIfChanged(keys);
        keys.clear();
        moves.sendIfChanged(keys);

        // then
        assertThat(sent)
                .containsExactly(
                        new ClientMsg.GameMoveInput(Set.of(Direction.UP)), new ClientMsg.GameMoveInput(Set.of()));
    }

    @Test
    @DisplayName("이동 중 비활성화하면 한 번만 정지하고 이후 입력을 무시한다")
    void stopsOnce() {
        // given
        moves.activate();
        moves.sendIfChanged(Set.of(Direction.RIGHT));
        sent.clear();

        // when
        moves.deactivate();
        moves.deactivate();
        moves.sendIfChanged(Set.of(Direction.RIGHT));

        // then
        assertThat(sent).containsExactly(new ClientMsg.GameMoveInput(Set.of()));
    }
}
