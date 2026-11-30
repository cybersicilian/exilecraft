package io.github.stainlessstasis.manifold.rules;

/**
 * One component's air pollution, gathered as it runs and handed out in batches so a busy factory costs one emit per
 * component per second, not one per tick. Running time arrives in any step size (a live tick, a 20-tick measured
 * step, a whole craft), so the total is the same however the clock steps.
 */
public final class PollutionAccumulator {
    /** Running time gathered before a batch goes out: one second. */
    public static final long BATCH_TICKS = PowerUnits.TICKS_PER_SECOND;

    private double pending;
    private long pendingTicks;

    /**
     * Records {@code ticks} of running at {@code perMinute} air per minute.
     *
     * @return the air to emit now: everything gathered once a second's worth of running has built up, else 0
     */
    public double accrue(double perMinute, long ticks) {
        if (ticks <= 0) return 0;
        pending += perMinute * ticks / PowerUnits.TICKS_PER_MINUTE;
        pendingTicks += ticks;
        return pendingTicks >= BATCH_TICKS ? drain() : 0;
    }

    /** Everything gathered and not yet emitted, which is then cleared. */
    public double drain() {
        double out = pending;
        pending = 0;
        pendingTicks = 0;
        return out;
    }

    public double pending() {
        return pending;
    }
}
