package com.cybersicilian.exile_core.client.perf;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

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
    static String sample(long now) {
        if (!ENABLED || unavailable || (nextSample != 0 && now - nextSample < 0)) return null;
        nextSample = now + 2_000_000_000L;
        try {
            long free = -1;
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os)
                free = os.getFreeMemorySize();
            long gc = 0;
            for (var bean : ManagementFactory.getGarbageCollectorMXBeans())
                gc += Math.max(0, bean.getCollectionTime());
            PRESSURE.sample(free, gc);
            return snapshot(free);
        } catch (RuntimeException | LinkageError unavailableHere) {
            unavailable = true;
            PRESSURE.level = Level.NORMAL;
            return null;
        }
    }

    enum Level { NORMAL, WATCH, TIGHT, CRITICAL }

    /** One watchdog writer. Require two consecutive readings at or beyond the new severity.
     * Recover one step at a time with a separate release threshold at each step. */
    static final class Pressure {
        private long previous = -1;
        private int priorDemand, good;
        long gcDelta;
        volatile Level level = Level.NORMAL;

        void sample(long available, long gcMillis) {
            gcDelta = previous < 0 ? 0 : Math.max(0, gcMillis - previous);
            previous = gcMillis;
            int mib = available < 0 ? -1 : (int)Math.min(Integer.MAX_VALUE, available >> 20);
            int demand = mib < 0 || mib >= 2048 ? 0 : mib >= 1024 ? 1 : mib >= 512 ? 2 : 3;
            if (gcDelta >= 150) demand = Math.max(demand, 2);
            int sustained = Math.min(priorDemand, demand);
            priorDemand = demand;
            int current = level.ordinal();
            if (sustained > current) {
                level = Level.values()[sustained];
                good = 0;
            } else {
                int recover = switch (level) {
                    case CRITICAL -> 768;
                    case TIGHT -> 1280;
                    case WATCH -> 2304;
                    default -> Integer.MAX_VALUE;
                };
                if (demand >= current || (mib >= 0 && mib < recover)) good = 0;
                else if (++good >= 3) {
                    level = Level.values()[current - 1];
                    good = 0;
                }
            }
        }
    }

    // Only additional actions beyond normal retention are recorded. No world references.
    private static final AtomicLong layers = new AtomicLong(), spares = new AtomicLong(),
            meshes = new AtomicLong(), paced = new AtomicLong(), particles = new AtomicLong();
    private static volatile int viewCap;
    private static long sequence;
    private static long lastWindow;

    public static void closedLayers(long bytes) { layers.addAndGet(bytes); }
    public static void deletedSpare(long bytes) { spares.addAndGet(bytes); }
    static void cooledMesh(long bytes) { meshes.addAndGet(bytes); }
    public static void limitedParticle() { particles.incrementAndGet(); }
    static void viewCap(int chunks) { viewCap = chunks; }
    public static boolean critical() { return PRESSURE.level == Level.CRITICAL; }
    public static int lookQueue(int max) { return Math.max(1, max >> PRESSURE.level.ordinal()); }
    static int meshIdleTicks() { return PRESSURE.level.ordinal() >= 2 ? 100 : 300; }

    record Reading(int level, long gc, long layers, long spares, long meshes, long uploads, long particles, int cap, int p99) {}
    static volatile java.util.function.Consumer<Reading> observer;

    // Numeric schema shared with Watch-Exilecraft. Drain deltas exactly once, even across reconnects.
    static String snapshot(long free) {
        long window = WINDOW.published;
        int p99 = window == lastWindow ? -1 : (int)(window & 255);
        lastWindow = window;
        Level level = PRESSURE.level;
        var r = new Reading(level.ordinal(), PRESSURE.gcDelta, layers.getAndSet(0), spares.getAndSet(0),
                meshes.getAndSet(0), paced.getAndSet(0), particles.getAndSet(0), viewCap, p99);
        var sink = observer;
        if (sink != null) sink.accept(r);
        return "Adaptive v1 " + ProcessHandle.current().pid() + " " + (++sequence) + " "
                + System.currentTimeMillis() + " " + level + " " + (free < 0 ? -1 : free >> 20)
                + " " + r.gc + " " + r.layers + " " + r.spares + " " + r.meshes + " " + r.uploads
                + " " + r.particles + " " + r.cap + " " + r.p99;
    }

    static void reset() { WINDOW.reset(); }

    static boolean frame(long nanos, boolean playing, java.util.function.DoubleSupplier limit) {
        return ENABLED && WINDOW.frame(nanos, playing, limit);
    }

    public static long cacheBudget(long bytes) {
        return bytes == Long.MAX_VALUE ? bytes : bytes >> PRESSURE.level.ordinal();
    }

    public static long uploadBudget(long nanos, int queued) {
        long result = budget(nanos, queued, WINDOW.slow, PRESSURE.level.ordinal() >= 2);
        if (!WINDOW.slow && result < nanos) paced.incrementAndGet();
        return result;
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
        // Publish the sequence and p99 together so a concurrent sample cannot repeat a window.
        private volatile long published;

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
            published = ((published & ~255L) + 256) | p99;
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
