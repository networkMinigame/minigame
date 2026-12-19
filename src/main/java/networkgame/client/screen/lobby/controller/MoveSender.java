package networkgame.client.screen.lobby.controller;

import java.util.function.Consumer;
import networkgame.client.screen.lobby.model.Player;
import networkgame.protocol.ClientMsg;

/**
 * 내 고양이의 위치나 방향이 마지막으로 보낸 값과 다를 때만 MOVE를 보낸다.
 * <p>EDT에서만 부른다. 보내는 방법은 생성할 때 받아서, 소켓 없이 테스트할 수 있다.</p>
 */
final class MoveSender {
    private final Consumer<ClientMsg> clientMessageSender;

    private ClientMsg.Move lastSentMove;

    MoveSender(Consumer<ClientMsg> clientMessageSender) {
        this.clientMessageSender = clientMessageSender;
    }

    void reset() {
        lastSentMove = null;
    }

    void sendIfChanged(Player localPlayer) {
        ClientMsg.Move move = new ClientMsg.Move(localPlayer.x(), localPlayer.y(), localPlayer.direction());
        if (move.equals(lastSentMove)) {
            return;
        }

        clientMessageSender.accept(move);
        lastSentMove = move;
    }
}
