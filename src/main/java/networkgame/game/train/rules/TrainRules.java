package networkgame.game.train.rules;

public final class TrainRules {
    private static final int MIN_PLAYERS = 2;
    private static final int MAX_PLAYERS = 4;

    // 실제로 움직여 보며 정할 임시값이다.
    public static final double PLAYER_PIXELS_PER_SECOND = 400;
    // 시작 위치에서 객차를 한 번 훑고(약 5.7초) 조금 남는 시간이다.
    public static final long TIME_LIMIT_MILLIS = 10_000;

    private TrainRules() {}

    public static boolean canStartWith(int playerCount) {
        return playerCount >= MIN_PLAYERS && playerCount <= MAX_PLAYERS;
    }
}
