package com.cybersicilian.exile_core.multiblock.form;

/** A loaded machine can wake on the tick it scheduled, even between staggered polls. */
public final class WorkDeadline {
    private WorkDeadline() {}

    /** Keep first discovery, blocked retries and overdue work on the existing poll phase.
     * The caller still schedules from now and never replays missed cycles. */
    public static boolean due(long now, long next, long position, int poll) {
        if (now < next) return false;
        return (next > 0 && now == next) || Math.floorMod(now + position, poll) == 0;
    }
}
