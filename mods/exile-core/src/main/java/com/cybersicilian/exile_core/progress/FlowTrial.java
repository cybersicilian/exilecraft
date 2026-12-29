package com.cybersicilian.exile_core.progress;

/** Compare the contents at the two ends. The machines in between are deliberately unknown. */
final class FlowTrial {
    enum Result { WAIT, DRAWN, SORTED, RESTORED, INVALID }

    private final long initialFeed;
    private long initialOutput;
    private final boolean replenish;
    private boolean drawn;

    FlowTrial(long feed, long output, boolean replenish) {
        initialFeed = feed;
        initialOutput = output;
        this.replenish = replenish;
    }

    // Negative counts mean mixed goods, a replaced endpoint or lost access.
    Result observe(long feed, long output) {
        if (feed < 0 || output < 0) return Result.INVALID;
        if (!replenish)
            return feed > initialFeed && output > initialOutput ? Result.SORTED : Result.WAIT;
        if (!drawn && feed < initialFeed) {
            drawn = true;
            return Result.DRAWN;
        }
        if (!drawn) initialOutput = output; // Goods delivered before any demand do not count.
        return drawn && feed >= initialFeed && output > initialOutput ? Result.RESTORED : Result.WAIT;
    }
}
