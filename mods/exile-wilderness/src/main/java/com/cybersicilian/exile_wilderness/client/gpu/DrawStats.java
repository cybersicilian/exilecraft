package com.cybersicilian.exile_wilderness.client.gpu;

import com.mojang.logging.LogUtils;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL33C.*;

/** Optional sampled GPU timestamps. No elapsed-query nesting, waiting or framebuffer reads. Render thread only. */
public final class DrawStats {
    private static final boolean ENABLED = Boolean.getBoolean("exilecraft.optimize.gpuTimers");
    private static final int SLOTS = 4;
    private final String pass;
    private final boolean interval;
    private long start, wall;
    private final int[] queries = new int[SLOTS * 2];
    private final boolean[] pending = new boolean[SLOTS];
    private int cursor, draws, samples, missed;
    private long nanos, bytes;
    private boolean open, supported, timestamps;

    public DrawStats(String pass) {
        this(pass, false);
    }

    DrawStats(String pass, boolean interval) {
        this.pass = pass;
        this.interval = interval;
    }

    public static boolean enabled() { return ENABLED; }

    public void uploaded(long size) {
        if (ENABLED) bytes += size;
    }

    public void begin() {
        if (!ENABLED) return;
        if (draws++ == 0 && queries[0] == 0) {
            boolean timers = GL.getCapabilities().OpenGL33 || GL.getCapabilities().GL_ARB_timer_query;
            timestamps = timers && glGetQueryi(GL_TIMESTAMP, GL_QUERY_COUNTER_BITS) >= 32;
            // Other renderers own their elapsed queries. Only timestamp pairs can cross mod callbacks.
            supported = timestamps || !interval && timers && glGetQueryi(GL_TIME_ELAPSED, GL_QUERY_COUNTER_BITS) >= 32;
            if (supported) glGenQueries(queries);
        }
        if (interval) start = System.nanoTime();
        if (!supported || (draws & 7) != 1) return;
        if (!timestamps && glGetQueryi(GL_TIME_ELAPSED, GL_CURRENT_QUERY) != 0) {
            missed++;
            return;
        }
        int i = cursor * 2;
        if (pending[cursor]) {
            if (glGetQueryObjecti(queries[i + 1], GL_QUERY_RESULT_AVAILABLE) == 0
                    || (timestamps && glGetQueryObjecti(queries[i], GL_QUERY_RESULT_AVAILABLE) == 0)) {
                missed++;
                return;
            }
            long elapsed = glGetQueryObjectui64(queries[i + 1], GL_QUERY_RESULT)
                    - (timestamps ? glGetQueryObjectui64(queries[i], GL_QUERY_RESULT) : 0L);
            if (elapsed >= 0) {
                nanos += elapsed;
                samples++;
            }
            pending[cursor] = false;
        }
        if (timestamps) glQueryCounter(queries[i], GL_TIMESTAMP);
        else glBeginQuery(GL_TIME_ELAPSED, queries[i + 1]);
        open = true;
    }

    int count() { return draws; }

    void cancelInterval() {
        if (!interval) throw new IllegalStateException("Cannot abandon an elapsed query");
        if (ENABLED) draws--;
        open = false;
    }

    public void end() {
        if (!ENABLED) return;
        if (interval) wall += System.nanoTime() - start;
        if (open) {
            if (timestamps) glQueryCounter(queries[cursor * 2 + 1], GL_TIMESTAMP);
            else glEndQuery(GL_TIME_ELAPSED);
            pending[cursor] = true;
            cursor = (cursor + 1) % SLOTS;
            open = false;
        }
        if (draws % 600 == 0) report();
    }

    private void report() {
        String source = timestamps ? "timestamp" : supported ? "elapsed" : "unavailable";
        if (interval) {
            LogUtils.getLogger().info("GPU {} source={} intervals={} meanWallNs={} timed={} meanGpuNs={} busy={}",
                    pass, source, draws, wall / draws, samples, samples == 0 ? "unavailable" : nanos / samples, missed);
            return;
        }
        LogUtils.getLogger().info("GPU {} source={} draws={} uploadedBytes={} timed={} meanGpuNs={} busy={}",
                pass, source, draws, bytes, samples, samples == 0 ? "unavailable" : nanos / samples, missed);
    }

    public void close() {
        if (!ENABLED) return;
        if (draws != 0 && draws % 600 != 0) report();
        if (queries[0] != 0) glDeleteQueries(queries);
        java.util.Arrays.fill(queries, 0);
        java.util.Arrays.fill(pending, false);
        open = supported = timestamps = false;
        cursor = draws = samples = missed = 0;
        nanos = bytes = wall = 0;
    }
}
