package com.cybersicilian.exile.rules.wiring;

/** A volatile two-threshold switch. One instance per input. Time is in server ticks. */
public final class ChargeRequest {
    private boolean active;
    private long pending = -1, sampled = -1, baseline, capacity;
    private int sources;
    private double drain;

    public boolean update(ChargeSignal signal, long now, int low, int high, int delay, int lead) {
        if (signal.sources() == 0 || signal.sources() != sources || signal.capacity() != capacity
                || now < sampled || now - sampled > 40) {
            sources = signal.sources();
            capacity = signal.capacity();
            active = false;
            pending = -1;
            sampled = now;
            baseline = signal.joules();
            drain = 0;
        }
        if (sources == 0) return false;
        // Estimate over whole seconds so a single tick of consumption is never extrapolated.
        if (now - sampled >= 20) {
            drain = Math.max(0, (baseline - signal.joules()) / (double) (now - sampled));
            baseline = signal.joules();
            sampled = now;
        }
        boolean start = signal.demand(active, low, high);
        if (!active && lead > 0 && drain > 0 && signal.joules() * 100 < capacity * high
                && signal.joules() - drain * lead <= capacity * low / 100.0) start = true;
        if (!start) {
            pending = -1;
            active = false;
        } else if (!active) {
            if (pending < 0) pending = now;
            active = now - pending >= delay;
        }
        return active;
    }
}
