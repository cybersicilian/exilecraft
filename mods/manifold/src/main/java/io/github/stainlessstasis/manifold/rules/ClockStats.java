package io.github.stainlessstasis.manifold.rules;

/** The engine's cost over the last {@link #WINDOW} ticks, for {@code /manifold stats}. No Minecraft types. */
public final class ClockStats {
    public static final int WINDOW = 100;

    private final long[] engineNanos = new long[WINDOW];
    private final long[] measuredNanos = new long[WINDOW];
    private final int[] steps = new int[WINDOW];
    private final int[] deferred = new int[WINDOW];
    private final long[] advancedTicks = new long[WINDOW];
    private final long[] droppedTicks = new long[WINDOW];
    private int cursor = 0;
    private int filled = 0;

    private int live;
    private int measured;
    private long largestBacklog;
    private long totalDropped;

    /** One tick of the clock: counts, measured steps run and put off, ticks advanced and dropped, its cost. */
    public void recordClock(int live, int measured, int steps, int deferred, long advanced, long dropped,
                            long backlog, long measuredNanos) {
        this.live = live;
        this.measured = measured;
        this.largestBacklog = backlog;
        this.totalDropped += dropped;
        this.steps[cursor] = steps;
        this.deferred[cursor] = deferred;
        this.advancedTicks[cursor] = advanced;
        this.droppedTicks[cursor] = dropped;
        this.measuredNanos[cursor] = measuredNanos;
        this.engineNanos[cursor] = measuredNanos;
        cursor = (cursor + 1) % WINDOW;
        filled = Math.min(filled + 1, WINDOW);
    }

    /** The whole engine's cost for the tick just recorded (power, scheduler, both clocks). */
    public void recordEngine(long nanos) {
        engineNanos[Math.floorMod(cursor - 1, WINDOW)] = nanos;
    }

    public Report report() {
        long engineSum = 0, engineMax = 0, measuredSum = 0, measuredMax = 0, advanced = 0, dropped = 0;
        int stepSum = 0, deferredSum = 0;
        for (int i = 0; i < filled; i++) {
            engineSum += engineNanos[i];
            engineMax = Math.max(engineMax, engineNanos[i]);
            measuredSum += measuredNanos[i];
            measuredMax = Math.max(measuredMax, measuredNanos[i]);
            stepSum += steps[i];
            deferredSum += deferred[i];
            advanced += advancedTicks[i];
            dropped += droppedTicks[i];
        }
        int n = Math.max(filled, 1);
        double dilation = advanced + dropped == 0 ? 0 : (double) dropped / (advanced + dropped);
        return new Report(live, measured, filled, engineSum / 1e6 / n, engineMax / 1e6, measuredSum / 1e6 / n,
                measuredMax / 1e6, stepSum, deferredSum, dilation, largestBacklog, totalDropped);
    }

    /**
     * @param dilation       the share of measured time dropped by the catch-up cap over the window (0 = full speed)
     * @param largestBacklog the most ticks any measured component owed at the last tick
     */
    public record Report(int live, int measured, int ticks, double meanEngineMs, double maxEngineMs,
                         double meanMeasuredMs, double maxMeasuredMs, int steps, int deferred, double dilation,
                         long largestBacklog, long totalDroppedTicks) {}
}
