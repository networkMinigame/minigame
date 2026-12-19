package networkgame.client.screen.result.model;

/** 순위 화면에 표시하는 참가자 정보와 서버에서 확정한 순위다. */
public record ResultEntry(String playerName, int character, int rank) {}
