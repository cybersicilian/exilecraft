package com.cybersicilian.exile_commons.world;

import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

/** A daily close can start an asynchronous round. Start the next day only
 * after its predecessor is visible, without advancing a busy day's cursor. */
final class DawnSchedule {
    private DawnSchedule() {}

    static void advance(long last,long today,int limit,BooleanSupplier busy,LongConsumer close) {
        // Retain the most recent week. An older absence must not turn the
        // current date into an extra eighth, finance-only dawn.
        long cursor=Math.max(last,today-limit);
        while(cursor<today && !busy.getAsBoolean()) close.accept(++cursor);
    }

    /** A periodic refresh may run before the daily handler, including on
     * reconnect. Never run the local simulation ahead of an unclosed dawn. */
    static long reportDay(long today,long last) {
        return last<0?today:Math.min(today,last);
    }

    static long checkpointTime(long ticks,long reported) {
        return reported>=0 && reported<ticks/24_000L ? reported*24_000L : ticks;
    }
}
