package networkgame.server;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import networkgame.server.session.WriteHandler;
import org.slf4j.LoggerFactory;

/** 요청 스레드에서 생성한 Reader와 Writer만 같은 기록을 물려받는다. */
final class TrialLog implements AutoCloseable {
    private static final InheritableThreadLocal<TrialLog> CURRENT = new InheritableThreadLocal<>();
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault());
    private final List<Line> lines = new ArrayList<>();
    private final Semaphore written = new Semaphore(0);

    record Line(String time, String level, String source, String message) {}

    static void install() {
        Logger logger = (Logger) LoggerFactory.getLogger("networkgame");
        var appender = new AppenderBase<ILoggingEvent>() {
            @Override
            protected void append(ILoggingEvent event) {
                TrialLog target = CURRENT.get();
                if (target != null) target.record(event);
            }
        };
        appender.setContext(logger.getLoggerContext());
        appender.start();
        logger.setAdditive(false);
        logger.setLevel(Level.TRACE);
        ((Logger) LoggerFactory.getLogger("networkgame.server.session")).setLevel(Level.TRACE);
        logger.addAppender(appender);
    }

    TrialLog() {
        CURRENT.set(this);
    }

    private synchronized void record(ILoggingEvent event) {
        String logger = event.getLoggerName();
        String source = logger.substring(logger.lastIndexOf('.') + 1);
        lines.add(new Line(
                TIME.format(event.getInstant()), event.getLevel().toString(), source, event.getFormattedMessage()));
        if (logger.equals(WriteHandler.class.getName())) {
            written.release();
        }
    }

    // Writer는 소켓을 비운 뒤 송신을 기록한다. 준비 단계의 마지막 기록까지 기다린다.
    void awaitWrites(int count) throws IOException, InterruptedException {
        if (!written.tryAcquire(count, 2, TimeUnit.SECONDS)) {
            throw new IOException("Writer의 송신 기록이 완료되지 않았습니다.");
        }
    }

    synchronized void clear() {
        lines.clear();
    }

    synchronized List<Line> snapshot() {
        return List.copyOf(lines);
    }

    @Override
    public void close() {
        CURRENT.remove();
    }
}
