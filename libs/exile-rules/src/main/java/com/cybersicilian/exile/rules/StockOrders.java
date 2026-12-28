package com.cybersicilian.exile.rules;

import java.util.function.Function;

/** One automatic batch per stock key and supply network. Read current jobs again after planning
 * and after a restart. Keeping a second list of reservations would strand cancelled orders. */
public final class StockOrders {
    private StockOrders() {}

    public static <K, J> boolean needed(K key, long target, long stored, long batch, Iterable<J> jobs,
                                       Function<J, K> output) {
        if (key == null || batch <= 0 || stored >= target || target <= 0) return false;
        for (J job : jobs) if (key.equals(output.apply(job))) return false;
        return true;
    }
}
