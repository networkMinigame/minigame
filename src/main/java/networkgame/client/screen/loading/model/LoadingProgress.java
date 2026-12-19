package networkgame.client.screen.loading.model;

import static networkgame.protocol.LoadingTiming.MIN_LOADING_MILLIS;

public final class LoadingProgress {
    private LoadingProgress() {}

    /** LOAD_GAME 이후 경과 시간에 해당하는 채움 비율을 반환한다. */
    public static double fractionAt(long elapsedMillis) {
        long filledMillis = Math.clamp(elapsedMillis, 0L, MIN_LOADING_MILLIS);
        return (double) filledMillis / MIN_LOADING_MILLIS;
    }
}
