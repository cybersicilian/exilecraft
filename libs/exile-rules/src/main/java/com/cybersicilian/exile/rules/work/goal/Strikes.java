package com.cybersicilian.exile.rules.work.goal;

/**
 * Invalidation counting (#2508), after Millénaire's invalidation window: a goal that fails (no path, its target
 * gone) more than {@code most} times within {@code window} ticks is rested for a while instead of being tried again
 * every second.
 */
public final class Strikes {
    private final int window, most;
    private long start = -1;
    private int count;

    public Strikes(int window, int most) {
        this.window = window;
        this.most = most;
    }

    /** Counts a failure at {@code now}; true when the goal has now failed too often and should rest. */
    public boolean strike(long now) {
        if (start < 0 || now - start > window) {
            start = now;
            count = 0;
        }
        return ++count > most;
    }

    public int count() {
        return count;
    }
}
