package networkgame.util;

import networkgame.protocol.ClientMsg;
import networkgame.protocol.ServerMsg;
import org.slf4j.event.Level;

/** 자주 오가는 이동 입력·좌표는 송신과 수신 양쪽에서 TRACE를 켰을 때만 기록한다. */
public final class MessageLog {
    private MessageLog() {}

    public static Level logLevelFor(ClientMsg message) {
        return switch (message) {
            case ClientMsg.Move move -> Level.TRACE;
            case ClientMsg.GameMoveInput gameMoveInput -> Level.TRACE;
            default -> Level.DEBUG;
        };
    }

    public static Level logLevelFor(ServerMsg message) {
        return switch (message) {
            case ServerMsg.Moved moved -> Level.TRACE;
            case ServerMsg.GameMoveState gameMoveState -> Level.TRACE;
            case ServerMsg.DogWaveState dogWaveState -> Level.TRACE;
            default -> Level.DEBUG;
        };
    }
}
