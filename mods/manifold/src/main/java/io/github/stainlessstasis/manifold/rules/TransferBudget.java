package io.github.stainlessstasis.manifold.rules;

/**
 * A rate limit counted in game ticks: {@code perTick} units refill each tick that passes, up to {@code burstTicks}
 * ticks' worth. Refilling by elapsed time, not per call, keeps the rate right whether a caller comes every tick,
 * every eighth tick (a hopper) or after a 20-tick step.
 */
public final class TransferBudget {
    private final double perTick;
    private final double cap;
    private double available;
    private long lastTick = Long.MIN_VALUE;

    public TransferBudget(double perTick, double burstTicks) {
        this.perTick = perTick;
        this.cap = perTick * burstTicks;
        this.available = cap;
    }

    /** Whole units that may move at {@code now}. */
    public int available(long now) {
        refill(now);
        return (int) Math.floor(available);
    }

    /** Takes {@code amount} units moved at {@code now}. */
    public void spend(long now, int amount) {
        refill(now);
        available = Math.max(0, available - amount);
    }

    private void refill(long now) {
        if (lastTick != Long.MIN_VALUE && now > lastTick) available = Math.min(cap, available + (now - lastTick) * perTick);
        if (now > lastTick) lastTick = now;
    }
}
