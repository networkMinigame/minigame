package networkgame.server;

import networkgame.protocol.ClientMsg;

enum GamePhase {
    LOBBY,
    LOADING,
    PLAYING,
    RESULT;

    boolean acceptsClientMessage(ClientMsg message) {
        return switch (message) {
            case ClientMsg.Join join -> this == LOBBY;
            case ClientMsg.Pong pong -> true;
            case ClientMsg.Move move -> allowsMove();
            case ClientMsg.GameMoveInput gameMoveInput -> false;
            case ClientMsg.StartRequest startRequest -> this == LOBBY;
            case ClientMsg.Ready ready -> this == LOBBY;
            case ClientMsg.Chat chat -> false;
            case ClientMsg.LoadComplete loadComplete -> this == LOADING;
        };
    }

    private boolean allowsMove() {
        return this == LOBBY || this == PLAYING;
    }
}
