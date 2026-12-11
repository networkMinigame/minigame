package networkgame.server;

import networkgame.protocol.ClientMsg;

/** 진행 단계는 DispatcherLoop 스레드에서만 변경한다. */
final class GameProgress {
    private GamePhase phase = GamePhase.LOBBY;

    GamePhase phase() {
        return phase;
    }

    boolean acceptsClientMessage(ClientMsg message) {
        return phase.acceptsClientMessage(message);
    }

    /** 이번 호출로 경기를 시작한 경우에만 true를 반환한다. */
    boolean startGameFromLobby() {
        if (phase != GamePhase.LOBBY) {
            return false;
        }
        phase = GamePhase.PLAYING;
        return true;
    }
}
