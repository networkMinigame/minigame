package networkgame.protocol;

/** 한 경기에서 확정된 참가자의 표시 정보와 순위다. */
public record GameStanding(int playerId, String name, int character, int rank) {}
