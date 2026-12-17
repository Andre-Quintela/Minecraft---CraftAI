package dev.craftai.bridge;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.LongSupplier;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;

/**
 * Captura WARN/ERROR (e exceções) do log do jogo num buffer em memória, com número sequencial e gameTime,
 * para {@code events.poll} e para asserções de log (vault: EP-08, Asserções Tipadas).
 */
final class LogCapture {
    record Entry(long seq, long wallMillis, long gameTime, String level, String logger, String thread,
                 String message, String exception) {}

    private static final int CAPACITY = 2_000;
    private static final Deque<Entry> BUFFER = new ArrayDeque<>();
    private static long seq;
    private static volatile LongSupplier gameTime = () -> -1;
    private static boolean installed;

    private LogCapture() {}

    static synchronized void install(LongSupplier gameTimeSupplier) {
        gameTime = gameTimeSupplier;
        if (installed) return;
        installed = true;
        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        Configuration config = ctx.getConfiguration();
        AbstractAppender appender = new AbstractAppender("CraftAICapture", null, null, true, Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                if (!event.getLevel().isMoreSpecificThan(Level.WARN)) return;
                // Mensagens do próprio CraftAI (ex.: "cenário X falhou") não são eventos do mod em teste.
                String loggerName = event.getLoggerName();
                if (loggerName != null && loggerName.startsWith("dev.craftai.bridge")) return;
                Throwable t = event.getThrown();
                String exception = null;
                if (t != null) {
                    exception = t.getClass().getName() + ": " + t.getMessage();
                    StackTraceElement[] st = t.getStackTrace();
                    if (st.length > 0) exception += " at " + st[0];
                }
                record(event.getLevel().name(), event.getLoggerName(), event.getThreadName(),
                        event.getMessage() == null ? "" : event.getMessage().getFormattedMessage(), exception);
            }
        };
        appender.start();
        config.addAppender(appender);
        LoggerConfig root = config.getRootLogger();
        root.addAppender(appender, Level.WARN, null);
        ctx.updateLoggers();
    }

    private static synchronized void record(String level, String logger, String thread, String message, String exception) {
        long gt;
        try {
            gt = gameTime.getAsLong();
        } catch (RuntimeException e) {
            gt = -1;
        }
        if (message.length() > 500) message = message.substring(0, 500) + "…";
        BUFFER.addLast(new Entry(++seq, System.currentTimeMillis(), gt, level, logger, thread, message, exception));
        while (BUFFER.size() > CAPACITY) BUFFER.removeFirst();
    }

    /** Entradas com seq maior que {@code afterSeq}. */
    static synchronized List<Entry> since(long afterSeq) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : BUFFER) if (e.seq > afterSeq) out.add(e);
        return out;
    }

    static synchronized long lastSeq() {
        return seq;
    }
}
