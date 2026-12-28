package com.cybersicilian.exile.rules;

/** Per-character automatic rescue. The next encounter starts after a quiet interval. */
public final class RescueWindow {
    private long until;

    public long until() { return until; }
    public void restore(long tick) { until = Math.max(0, tick); }
    public boolean available(long now) { return now >= until; }
    public void spent(long now, int quietTicks) { until = now + quietTicks; }

    /** Fighting without spending a rescue never takes the first rescue away. */
    public void hit(long now, int quietTicks) {
        if (!available(now)) spent(now, quietTicks);
    }
}
