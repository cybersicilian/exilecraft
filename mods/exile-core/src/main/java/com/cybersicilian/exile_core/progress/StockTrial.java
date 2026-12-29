package com.cybersicilian.exile_core.progress;

/** Sample only the boundaries. A stock target can be a physical limit or a chosen set point. */
final class StockTrial {
    enum Result { WAIT, DRAWN, DELIVERED, REGULATED, OVERFLOW, INVALID }

    private final long source;
    private long destination;
    private final boolean regulate;
    private boolean drawn;
    private int steady;

    StockTrial(long source, long destination, boolean regulate) {
        this.source = source;
        this.destination = destination;
        this.regulate = regulate;
    }

    // Once per ten ticks. A delivery can pass through intermediate stores before it arrives.
    Result observe(long remaining, long received) {
        if (remaining < 0 || received < 0) return Result.INVALID;
        if (regulate && remaining > source) return Result.OVERFLOW;
        if (!drawn && remaining < source) {
            drawn = true;
            if (!regulate && received > destination) return Result.DELIVERED;
            return Result.DRAWN;
        }
        if (!drawn) {
            // An unrelated delivery before the draw cannot complete a later transfer.
            destination = received;
            return Result.WAIT;
        }
        if (!regulate) return received > destination ? Result.DELIVERED : Result.WAIT;
        steady = remaining == source ? steady + 1 : 0;
        return steady >= 5 ? Result.REGULATED : Result.WAIT;
    }
}
