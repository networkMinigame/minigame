package networkgame.util;

import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import org.slf4j.event.Level;

/** 자주 오가는 이동 좌표는 송신과 수신 양쪽에서 TRACE를 켰을 때만 기록한다. */
public final class MessageLog {
    private MessageLog() {}

    public static Level level(ClientMsg message) {
        return message instanceof ClientMsg.Move ? Level.TRACE : Level.DEBUG;
    }

    public static Level level(ServerMsg message) {
        return switch (message) {
            case ServerMsg.Moved moved -> Level.TRACE;
            case ServerMsg.GameMoveState gameMoveState -> Level.TRACE;
            default -> Level.DEBUG;
        };
    }
}
