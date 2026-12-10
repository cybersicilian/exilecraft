package com.cybersicilian.exile_core.budget;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;

/**
 * How full the heap's long-lived generation is, for caches that should let go only when memory is really short (#1047).
 * Total heap use is a poor signal: it counts garbage the next young collection frees, so it reads high all the time on a
 * busy server. The tenured pool's use as of its last collection counts what survived, which is what a cache adds to.
 * The tenured pool is found without naming a collector: it is the heap pool that reports both collection usage and a
 * usage threshold (G1 Old Gen, Tenured Gen, PS Old Gen; eden and survivor spaces support no usage threshold). When no
 * collection has measured it yet, or no such pool exists, the pool's or the heap's current use stands in: an
 * overestimate, so a caller errs toward letting go, as it did before it asked.
 */
public final class HeapPressure {
    private static MemoryPoolMXBean tenured;
    private static boolean searched;

    private HeapPressure() {}

    /** The tenured generation's live share of the most it may grow to, from 0 to 1. */
    public static double tenuredFill() {
        MemoryPoolMXBean pool = tenured();
        long heapMax = Runtime.getRuntime().maxMemory();
        if (pool != null) {
            MemoryUsage after = pool.getCollectionUsage();
            MemoryUsage now = pool.getUsage();
            long used = after != null && after.getUsed() > 0 ? after.getUsed() : now.getUsed();
            long max = now.getMax() > 0 ? now.getMax() : heapMax;
            return Math.min(1.0, (double) used / max);
        }
        Runtime rt = Runtime.getRuntime();
        return Math.min(1.0, (double) (rt.totalMemory() - rt.freeMemory()) / heapMax);
    }

    private static synchronized MemoryPoolMXBean tenured() {
        if (!searched) {
            searched = true;
            for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
                if (pool.getType() == MemoryType.HEAP && pool.isValid()
                        && pool.isCollectionUsageThresholdSupported() && pool.isUsageThresholdSupported()) {
                    tenured = pool;
                    break;
                }
            }
        }
        return tenured;
    }
}
