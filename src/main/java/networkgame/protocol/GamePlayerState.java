package networkgame.protocol;

/** 서버가 계산한 경기 논리 좌표와 마지막으로 바라보는 방향이다. */
public record GamePlayerState(int id, double x, double y, Direction direction) {}
