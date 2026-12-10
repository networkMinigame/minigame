package networkgame.util;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/** 동기 콘솔 출력이므로 로그를 기록하는 스레드가 호출 스레드다. */
public final class ThreadIdConverter extends ClassicConverter {
    @Override
    public String convert(ILoggingEvent event) {
        return Long.toString(Thread.currentThread().threadId());
    }
}
