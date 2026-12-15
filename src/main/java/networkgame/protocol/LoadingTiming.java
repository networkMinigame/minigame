package networkgame.protocol;

/** 서버의 START 시점과 클라이언트 로딩 진행 바가 함께 쓰는 로딩 시간 기준. */
public final class LoadingTiming {
    /** 서버는 LOAD_GAME을 보낸 때부터, 클라이언트는 받은 때부터 잰다. */
    public static final long MIN_LOADING_MILLIS = 2_000;

    private LoadingTiming() {}
}
