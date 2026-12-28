package com.cybersicilian.exile_core.client.perf;

import java.lang.management.ManagementFactory;
import java.util.Arrays;

/** One render-thread controller. The existing frame watcher publishes only memory signals.
 * No world references, polling on the render thread, or writes to player preferences. */
public final class CompactPacing {
    private CompactPacing() {}

    private static boolean option(String name, boolean fallback) {
        return Boolean.parseBoolean(System.getProperty("exilecraft.optimize." + name, Boolean.toString(fallback)));
    }

    private static final boolean COMPACT = Boolean.getBoolean("exilecraft.compact");
    static final boolean ENABLED = option("framePacing", COMPACT);
    private static final boolean CAP = COMPACT && option("lightEffects", false);
    private static final Window WINDOW = new Window();
    private static final Pressure PRESSURE = new Pressure();
    private static long nextSample;
    private static boolean unavailable;

    public static int limit(int vanilla) {
        return CAP && vanilla > 60 ? 60 : vanilla;
    }

    // Existing watchdog thread only. Disable this probe on a stripped JRE.
    static void sample(long now) {
        if (!ENABLED || unavailable || (nextSample != 0 && now - nextSample < 0)) return;
        nextSample = now + 2_000_000_000L;
        try {
            long free = -1;
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os)
                free = os.getFreeMemorySize();
            long gc = 0;
            for (var bean : ManagementFactory.getGarbageCollectorMXBeans())
                gc += Math.max(0, bean.getCollectionTime());
            PRESSURE.sample(free, gc);
        } catch (RuntimeException | LinkageError unavailableHere) {
            unavailable = true;
            PRESSURE.tight = false;
        }
    }

    static final class Pressure {
        private long previous = -1;
        private int bad, good;
        volatile boolean tight;

        void sample(long available, long gcMillis) {
            boolean collecting = previous >= 0 && gcMillis - previous >= 150;
            previous = gcMillis;
            if (collecting || available >= 0 && available < (768L << 20)) {
                good = 0;
                if (++bad >= 2) tight = true;
            } else {
                bad = 0;
                if (available >= 0 && available < (1280L << 20)) good = 0;
                else if (++good >= 3) tight = false;
            }
        }
    }

    static void reset() { WINDOW.reset(); }

    static boolean frame(long nanos, boolean playing, java.util.function.DoubleSupplier limit) {
        return ENABLED && WINDOW.frame(nanos, playing, limit);
    }

    public static long cacheBudget(long bytes) {
        return PRESSURE.tight && bytes != Long.MAX_VALUE ? bytes / 4 : bytes;
    }

    public static long uploadBudget(long nanos, int queued) {
        return budget(nanos, queued, WINDOW.slow, PRESSURE.tight);
    }

    // Sodium estimates upload cost before submitting work. Keep its bypass for immediate builds
    // and restore its own throughput when initial terrain backs up.
    static long budget(long nanos, int queued, boolean slow, boolean tight) {
        if (queued >= 128 || !(slow || tight)) return nanos;
        return Math.min(nanos, queued >= 64 ? 2_000_000L : 1_500_000L);
    }

    static final class Window {
        private final int[] millis = new int[251];
        private int frames, over50, over100, strikes;
        private long elapsed;
        private boolean slow, active;
        private int p99;

        int p99Millis() { return p99; }
        boolean slow() { return slow; }

        private void clear() {
            Arrays.fill(millis, 0);
            frames = over50 = over100 = 0;
            elapsed = 0;
        }

        void reset() {
            clear();
            strikes = 0;
            slow = active = false;
        }

        boolean frame(long nanos, boolean playing, java.util.function.DoubleSupplier limit) {
            if (!playing) {
                if (active) reset();
                return false;
            }
            // Ignore the crossing from a menu, a background frame or a different world.
            if (!active || nanos <= 0) {
                active = true;
                return false;
            }
            elapsed += nanos;
            frames++;
            millis[(int) Math.min(250, nanos / 1_000_000)]++;
            if (nanos > 50_000_000L) over50++;
            if (nanos > 100_000_000L) over100++;
            if (elapsed < 5_000_000_000L) return false;
            int tail = frames / 100;
            p99 = 250;
            while (p99 > 0 && (tail -= millis[p99]) >= 0) p99--;
            double cap = limit.getAsDouble();
            double threshold = cap > 0 ? Math.max(40, 1750 / cap) : 40;
            slow = frames >= 20 && ((p99 >= threshold && over50 >= 3)
                    || (over100 >= 2 && threshold < 100));
            clear();
            if (!slow) strikes = 0;
            else if (++strikes >= 3) {
                strikes = 0;
                return true;
            }
            return false;
        }
    }
}
