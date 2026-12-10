package networkgame.server;

/**
 * 게임 진행 단계와 전이 조건을 관리하는 모델이다.
 * 소켓과 화면에 의존하지 않으며, 실제 사용 시 DispatcherLoop 스레드에서만 변경한다.
 * 참가자 검증과 메시지 전송은 호출자가 담당한다.
 */
final class GameProgress {
    private GamePhase phase = GamePhase.LOBBY;

    GamePhase phase() {
        return phase;
    }

    /**
     * 로비에서 경기 진행 단계로 전환한다.
     * 이미 시작한 경우 상태를 변경하지 않는다.
     *
     * @return 이번 호출로 시작했으면 true, 이미 시작했다면 false
     */
    boolean startGameFromLobby() {
        if (phase != GamePhase.LOBBY) {
            return false;
        }
        phase = GamePhase.PLAYING;
        return true;
    }
}
