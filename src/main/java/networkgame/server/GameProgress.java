package networkgame.server;

/** 진행 상태를 관리한다. 변경은 DispatcherLoop 스레드에서 수행한다. */
final class GameProgress {
    private GamePhase phase = GamePhase.LOBBY;

    GamePhase phase() {
        return phase;
    }

    /** 로비에서만 시작한다. 이미 시작했다면 false를 반환한다. */
    boolean startGameFromLobby() {
        if (phase != GamePhase.LOBBY) {
            return false;
        }
        phase = GamePhase.PLAYING;
        return true;
    }
}
