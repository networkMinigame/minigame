package networkgame.server;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.slf4j.LoggerFactory;

/** 지정한 클래스의 로그만 수집하고 테스트가 끝나면 상속된 로그 수준까지 원래대로 돌린다. */
public final class LogCapture implements AutoCloseable {
    private final Logger logger;
    private final Level previousLevel;
    private final ListAppender<ILoggingEvent> listAppender = new ListAppender<>();

    public LogCapture(Class<?> source, Level level) {
        logger = (Logger) LoggerFactory.getLogger(source);
        previousLevel = logger.getLevel();
        logger.setLevel(level);
        listAppender.start();
        logger.addAppender(listAppender);
    }

    public List<ILoggingEvent> events() {
        return List.copyOf(listAppender.list);
    }

    @Override
    public void close() {
        logger.detachAppender(listAppender);
        listAppender.stop();
        logger.setLevel(previousLevel);
    }
}
