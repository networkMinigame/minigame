package networkgame.protocol;

/**
 * 입장을 거절한 이유.
 */
public enum RejectReason {
    /** 4명이 다 찼다. */
    FULL,
    /** 같은 이름이 이미 들어와 있다. */
    NAME_TAKEN,
    /** 게임이 시작되어 신규 참가자를 받지 않는다. */
    GAME_STARTED
}
