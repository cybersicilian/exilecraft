package com.cybersicilian.exile.rules.ai;

import java.util.function.LongSupplier;

/**
 * The writer's call budget (docs/exile-ai.md § Cost and budgets): a cap per UTC day and a cap for the whole world.
 * Past either, templates. An answer read back from the store never spends it. The world's count is saved with the
 * world ({@link #usedInWorld}, and the constructor takes it back). Thread-safe.
 */
public final class Budget {
    private static final long DAY_MS = 86_400_000L;

    private final int perDay;
    private final int perWorld;
    private final LongSupplier clockMs;
    private long day = Long.MIN_VALUE;
    private int usedToday;
    private int usedInWorld;

    public Budget(int perDay, int perWorld, int usedInWorld, LongSupplier clockMs) {
        this(perDay, perWorld, new Usage(Long.MIN_VALUE, 0, usedInWorld), clockMs);
    }

    public record Usage(long day, int today, int world) {}

    public synchronized Usage snapshot() {
        roll();
        return new Usage(day, usedToday, usedInWorld);
    }

    public Budget(int perDay, int perWorld, Usage saved, LongSupplier clockMs) {
        this.perDay = perDay;
        this.perWorld = perWorld;
        this.day = saved.day();
        this.usedToday = saved.today();
        this.usedInWorld = saved.world();
        this.clockMs = clockMs;
    }

    /** Takes one call if both caps allow it. */
    public synchronized boolean tryTake() {
        roll();
        if (usedToday >= perDay || usedInWorld >= perWorld) return false;
        usedToday++;
        usedInWorld++;
        return true;
    }

    public synchronized int usedToday() {
        roll();
        return usedToday;
    }

    public synchronized int usedInWorld() {
        return usedInWorld;
    }

    private void roll() {
        long now = Math.floorDiv(clockMs.getAsLong(), DAY_MS);
        if (now != day) {
            day = now;
            usedToday = 0;
        }
    }
}
