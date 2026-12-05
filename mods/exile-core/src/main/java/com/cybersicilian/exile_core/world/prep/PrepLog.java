package com.cybersicilian.exile_core.world.prep;

import com.cybersicilian.exile_core.ExileCore;
import javax.annotation.Nullable;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/**
 * The latest line the server logged while a world is made, for the loading screen's live feedback: what the mods say
 * they're doing as they do it. Only INFO lines off the render thread count (warnings and errors are for the log, not
 * a player waiting on a world), and nothing is kept once the world is ready.
 */
public final class PrepLog extends AbstractAppender {
    private static final int MAX = 240;
    private static volatile @Nullable String last;
    private static boolean installed;

    private PrepLog() {
        super("ExileWorldPrep", null, null, true, Property.EMPTY_ARRAY);
    }

    /** Adds the appender to the root logger, once (the client calls it; a dedicated server has no screen to feed). */
    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            PrepLog appender = new PrepLog();
            appender.start();
            ctx.getConfiguration().addAppender(appender);
            ctx.getConfiguration().getRootLogger().addAppender(appender, Level.INFO, null);
            ctx.updateLoggers();
        } catch (RuntimeException | LinkageError ex) { // a different logging backend costs the line, not the screen
            ExileCore.LOGGER.warn("World prep: can't follow the log ({})", ex.toString());
        }
    }

    /** The latest line while a world is made, or null. */
    public static @Nullable String last() {
        return WorldPrep.running() ? last : null;
    }

    @Override
    public void append(LogEvent event) {
        if (!WorldPrep.running()) {
            last = null;
            return;
        }
        if (event.getLevel() != Level.INFO || "Render thread".equals(event.getThreadName())) {
            return;
        }
        String logger = event.getLoggerName();
        if (logger != null && logger.endsWith("ChunkProgressListener")) {
            return;
        }
        String text = event.getMessage().getFormattedMessage();
        if (text != null && !text.isBlank()) {
            last = text.length() > MAX ? text.substring(0, MAX) : text;
        }
    }
}
