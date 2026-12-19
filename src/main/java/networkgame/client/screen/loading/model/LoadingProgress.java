package networkgame.client.screen.loading.model;

import static networkgame.protocol.LoadingTiming.MIN_LOADING_MILLIS;
import static networkgame.protocol.LoadingTiming.TUTORIAL_DISPLAY_MILLIS;

import java.util.concurrent.TimeUnit;

public final class LoadingProgress {
    private final long loadingStartedNanos;
    private Long tutorialStartedNanos;

    public LoadingProgress(long loadingStartedNanos) {
        this.loadingStartedNanos = loadingStartedNanos;
    }

    public double loadingFraction(long nowNanos) {
        return fractionAt(elapsedMillis(loadingStartedNanos, nowNanos));
    }

    public boolean hasFinishedLoading(long nowNanos) {
        return elapsedMillis(loadingStartedNanos, nowNanos) >= MIN_LOADING_MILLIS;
    }

    public boolean hasStartedTutorial() {
        return tutorialStartedNanos != null;
    }

    public void startTutorial(long nowNanos) {
        tutorialStartedNanos = nowNanos;
    }

    public long tutorialRemainingMillis(long nowNanos) {
        return Math.max(0, TUTORIAL_DISPLAY_MILLIS - elapsedMillis(tutorialStartedNanos, nowNanos));
    }

    private static long elapsedMillis(long startedNanos, long nowNanos) {
        return TimeUnit.NANOSECONDS.toMillis(nowNanos - startedNanos);
    }

    /** LOAD_GAME 이후 경과 시간에 해당하는 채움 비율을 반환한다. */
    public static double fractionAt(long elapsedMillis) {
        long filledMillis = Math.clamp(elapsedMillis, 0L, MIN_LOADING_MILLIS);
        return (double) filledMillis / MIN_LOADING_MILLIS;
    }
}
