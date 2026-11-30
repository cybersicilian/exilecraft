package io.github.stainlessstasis.manifold.rules;

/**
 * The measured clock's arithmetic (docs/simulation-engine.md, "Performance"). No Minecraft types, so JUnit tests it.
 *
 * @param stepTicks       ticks a measured component covers per step (20 by default)
 * @param budgetNanos     the share of each server tick the measured clock may spend
 * @param maxCatchUpSteps the most steps one late step may cover; ticks owed beyond it are dropped (time dilation)
 */
public record ClockSettings(int stepTicks, long budgetNanos, int maxCatchUpSteps) {
    public static final ClockSettings DEFAULT = new ClockSettings(20, 2_000_000L, 5);

    public ClockSettings {
        if (stepTicks < 1) throw new IllegalArgumentException("stepTicks must be at least 1");
        if (budgetNanos < 0) throw new IllegalArgumentException("budgetNanos must not be negative");
        if (maxCatchUpSteps < 1) throw new IllegalArgumentException("maxCatchUpSteps must be at least 1");
    }

    /** The most ticks one step may cover. */
    public int maxStepTicks() {
        return stepTicks * maxCatchUpSteps;
    }

    /** Ticks a step covers when {@code owed} ticks have passed since the component last moved. */
    public int stepFor(long owed) {
        return (int) Math.clamp(owed, 0, maxStepTicks());
    }

    /** Ticks owed beyond the catch-up cap: time a distant factory loses rather than spike the server. */
    public long droppedFor(long owed) {
        return Math.max(owed - maxStepTicks(), 0);
    }

    /**
     * The next tick after {@code now} on a component's phase grid. Components of one line share a phase, so a line
     * steps together; phases spread lines across the step.
     */
    public long nextDue(long now, int phase) {
        long offset = Math.floorMod(phase, stepTicks);
        long base = now - Math.floorMod(now - offset, stepTicks);
        return base + stepTicks;
    }

    /**
     * How many times something with a period of {@code periodTicks} fits in a measured window: a measured input
     * buffer stretches by this many batches so one coarse hand-over never throttles a line.
     */
    public static int perWindow(int windowTicks, long periodTicks) {
        if (windowTicks <= 0) return 0;
        long period = Math.max(periodTicks, 1);
        return (int) Math.min((windowTicks + period - 1) / period, Integer.MAX_VALUE);
    }
}
