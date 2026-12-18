package networkgame.game.dodge;

/** 한 참가자의 남은 목숨과 서버 경기 시각 기준의 무적 종료 시각이다. */
record DodgeHealth(int lives, long invulnerableUntilMillis) {
    private static final int INITIAL_LIVES = 3;
    private static final long INVULNERABLE_MILLIS = 1_000;

    static DodgeHealth initial() {
        return new DodgeHealth(INITIAL_LIVES, 0);
    }

    boolean canBeHitAt(long nowMillis) {
        return lives > 0 && !isInvulnerableAt(nowMillis);
    }

    boolean isInvulnerableAt(long nowMillis) {
        return nowMillis < invulnerableUntilMillis;
    }

    /** 피격을 처리한 tick의 끝부터 1초간 무적이며 마지막 목숨을 잃으면 무적을 부여하지 않는다. */
    DodgeHealth afterHit(long nowMillis) {
        if (!canBeHitAt(nowMillis)) return this;
        int remaining = lives - 1;
        return new DodgeHealth(remaining, remaining == 0 ? 0 : nowMillis + INVULNERABLE_MILLIS);
    }
}
