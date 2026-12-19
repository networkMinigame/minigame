package networkgame.client.screen.lobby.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import networkgame.client.screen.lobby.model.Player;
import networkgame.protocol.ClientMsg;
import networkgame.protocol.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoveSenderTest {

    private final List<ClientMsg> sentMessages = new ArrayList<>();
    private final MoveSender moveSender = new MoveSender(sentMessages::add);

    @Test
    @DisplayName("처음 넌긴 위치는 MOVE로 보낸다")
    void sendsFirstPosition() {
        // given
        Player player = new Player(0, "모카", 0, 300, 400, Direction.DOWN, false, false);

        // when
        moveSender.sendIfChanged(player);

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Move(300, 400, Direction.DOWN));
    }

    @Test
    @DisplayName("위치와 방향이 그대로면 다시 보내지 않는다")
    void skipsUnchangedPosition() {
        // given
        Player player = new Player(0, "모카", 0, 300, 400, Direction.DOWN, false, false);
        moveSender.sendIfChanged(player);
        sentMessages.clear();

        // when
        moveSender.sendIfChanged(new Player(0, "모카", 0, 300, 400, Direction.DOWN, false, false));

        // then
        assertThat(sentMessages).isEmpty();
    }

    @Test
    @DisplayName("벽 끝에서 방향만 바뀌어도 MOVE로 보낸다")
    void sendsDirectionOnlyChange() {
        // given
        Player player = new Player(0, "모카", 0, 300, 400, Direction.DOWN, false, false);
        moveSender.sendIfChanged(player);
        sentMessages.clear();

        // when
        moveSender.sendIfChanged(new Player(0, "모카", 0, 300, 400, Direction.LEFT, false, false));

        // then
        assertThat(sentMessages).containsExactly(new ClientMsg.Move(300, 400, Direction.LEFT));
    }
}
