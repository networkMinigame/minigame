package networkgame.server;

/** 서버의 게임 진행 단계. 단계 변경은 DispatcherLoop 스레드에서 수행한다. */
enum GamePhase {
    /** 입장과 게임 시작을 기다리는 단계. */
    LOBBY,
    /** 미니게임을 진행하는 단계. */
    PLAYING,
    /** 경기 결과를 표시하는 단계. 실제 전환은 종료 판정 구현에서 연결한다. */
    RESULT
}
