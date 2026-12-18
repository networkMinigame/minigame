package networkgame.game.dodge;

import networkgame.protocol.Direction;

/** 강아지 한 마리의 서버 상태. lane은 0부터 시작하는 행 또는 열이고 direction은 진행 방향이다. */
public record DogCharge(long id, Direction direction, int lane, Phase phase, DodgeArena.Position position) {
    public enum Phase {
        WARNING,
        CHARGING
    }
}
