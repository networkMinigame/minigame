package networkgame.server;

import networkgame.protocol.ClientMsg;

/** 서버 진행 단계별로 처리할 요청을 정의한다. */
enum GamePhase {
    LOBBY,
    PLAYING,
    RESULT;

    boolean acceptsClientMessage(ClientMsg message) {
        return switch (message) {
            case ClientMsg.Join join -> this == LOBBY;
            case ClientMsg.Pong pong -> true;
            case ClientMsg.Move move -> this != RESULT;
            case ClientMsg.StartRequest startRequest -> this == LOBBY;
            case ClientMsg.Ready ready -> false;
            case ClientMsg.Chat chat -> false;
        };
    }
}
