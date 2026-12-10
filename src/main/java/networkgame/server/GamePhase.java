package networkgame.server;

import networkgame.protocol.ClientMsg;

enum GamePhase {
    LOBBY,
    LOADING,
    PLAYING,
    RESULT;

    boolean acceptsClientMessage(ClientMsg message) {
        return switch (message) {
            case ClientMsg.Join join -> this != RESULT;
            case ClientMsg.Pong pong -> true;
            case ClientMsg.Move move -> this == LOBBY || this == PLAYING;
            case ClientMsg.LoadComplete complete -> this == LOADING;
            case ClientMsg.StartRequest startRequest -> this == LOBBY;
            case ClientMsg.Ready ready -> false;
            case ClientMsg.Chat chat -> false;
        };
    }
}
