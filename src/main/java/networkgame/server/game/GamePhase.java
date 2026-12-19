package networkgame.server.game;

import networkgame.protocol.ClientMsg;

public enum GamePhase {
    LOBBY,
    LOADING,
    PLAYING,
    RESULT;

    boolean acceptsClientMessage(ClientMsg message) {
        return switch (message) {
            case ClientMsg.Join join -> this == LOBBY;
            case ClientMsg.Pong pong -> true;
            case ClientMsg.Move move -> this == LOBBY;
            case ClientMsg.GameMoveInput gameMoveInput -> this == PLAYING;
            case ClientMsg.TrainCount trainCount -> this == PLAYING;
            case ClientMsg.StartRequest startRequest -> this == LOBBY;
            case ClientMsg.Ready ready -> this == LOBBY;
            case ClientMsg.ContinueVote vote -> this == RESULT;
            case ClientMsg.Chat chat -> false;
            case ClientMsg.LoadComplete loadComplete -> this == LOADING;
        };
    }
}
