package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory.FactoryClock;
import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import io.github.stainlessstasis.manifold.rules.ClockStats;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The clock's scheduling with a fake timer: live never waits, measured waits for the budget, catch-up is capped. */
class FactoryClockTest {
    private static final long MS = 1_000_000L;

    /** A component that records its steps and costs {@code costNanos} of fake time per step. */
    private static final class Recorder implements Steppable {
        final List<Integer> dts = new ArrayList<>();
        final long[] time;
        final long costNanos;
        int window = -1;

        Recorder(long[] time, long costNanos) {
            this.time = time;
            this.costNanos = costNanos;
        }

        @Override public void step(long currentTick, int dt) {
            dts.add(dt);
            time[0] += costNanos;
        }

        @Override public void setMeasuredWindow(int ticks) { window = ticks; }

        long ticksAdvanced() { return dts.stream().mapToLong(Integer::longValue).sum(); }
    }

    private static List<Recorder> recorders(int count, long[] time, long cost) {
        List<Recorder> list = new ArrayList<>();
        for (int i = 0; i < count; i++) list.add(new Recorder(time, cost));
        return list;
    }

    /** Every recorder in one line (phase 0); its anchor says whether it is loaded. */
    private static FactoryClock<Boolean> clockOver(ClockSettings settings, long[] time, List<Recorder> measured,
                                                  List<Recorder> live) {
        FactoryClock<Boolean> clock = new FactoryClock<>(settings, () -> time[0]);
        List<FactoryClock.Entry<Boolean>> order = new ArrayList<>();
        for (Recorder r : live) order.add(new FactoryClock.Entry<>(r, true, 0));
        for (Recorder r : measured) order.add(new FactoryClock.Entry<>(r, false, 0));
        clock.setOrder(order);
        return clock;
    }

    @Test
    void liveStepsEveryTickAndMeasuredEveryStep() {
        long[] time = {0};
        Recorder live = new Recorder(time, 0);
        Recorder measured = new Recorder(time, 0);
        FactoryClock<Boolean> clock = clockOver(ClockSettings.DEFAULT, time, List.of(measured), List.of(live));
        for (long tick = 1; tick <= 100; tick++) clock.tick(tick, anchor -> anchor);

        assertEquals(100, live.dts.size());
        assertTrue(live.dts.stream().allMatch(dt -> dt == 1));
        assertEquals(0, live.window);
        assertEquals(20, measured.window);
        // Phase 0 steps on ticks 20, 40, 60, 80, 100; the first covers ticks 1-20.
        assertEquals(List.of(20, 20, 20, 20, 20), measured.dts);
    }

    @Test
    void budgetDefersMeasuredWorkButNeverLiveWork() {
        long[] time = {0};
        List<Recorder> measured = recorders(10, time, MS); // each step costs 1 ms of a 2 ms budget
        List<Recorder> live = recorders(3, time, MS);
        FactoryClock<Boolean> clock = clockOver(ClockSettings.DEFAULT, time, measured, live);

        for (long tick = 1; tick <= 20; tick++) clock.tick(tick, anchor -> anchor);
        assertEquals(2, measured.stream().filter(r -> !r.dts.isEmpty()).count(), "2 ms buys two 1 ms steps");
        assertEquals(8, clock.stats().report().deferred());

        for (long tick = 21; tick <= 24; tick++) clock.tick(tick, anchor -> anchor);
        // The deferred ones go first, two a tick, and each step covers the ticks it waited.
        assertEquals(List.of(20), measured.get(0).dts);
        assertEquals(List.of(21), measured.get(2).dts);
        assertEquals(List.of(22), measured.get(4).dts);
        assertEquals(List.of(24), measured.get(9).dts);
        for (Recorder r : live) assertEquals(24, r.dts.size(), "live components never wait");
    }

    @Test
    void catchUpIsCappedAndTheRestIsDilation() {
        long[] time = {0};
        ClockSettings settings = new ClockSettings(20, 0, 2); // no budget: one step a tick; at most 40 ticks a step
        List<Recorder> measured = recorders(100, time, 1);
        FactoryClock<Boolean> clock = clockOver(settings, time, measured, List.of());

        int ticks = 1000;
        for (long tick = 1; tick <= ticks; tick++) clock.tick(tick, anchor -> anchor);

        int largest = measured.stream().flatMap(r -> r.dts.stream()).mapToInt(Integer::intValue).max().orElseThrow();
        assertEquals(40, largest, "a late step covers at most maxCatchUpSteps steps");
        // One step a tick for 100 components: each moves about every 100 ticks but advances only 40.
        long advanced = measured.stream().mapToLong(Recorder::ticksAdvanced).sum();
        assertTrue(advanced < (long) ticks * measured.size() / 2, "distant factories slowed down: " + advanced);
        ClockStats.Report report = clock.stats().report();
        assertTrue(report.dilation() > 0.4, "dilation recorded: " + report.dilation());
        assertTrue(report.totalDroppedTicks() > 0);
        assertTrue(report.largestBacklog() > 40);
    }

    @Test
    void aComponentComingBackIntoViewCatchesUpOnce() {
        long[] time = {0};
        Recorder r = new Recorder(time, 0);
        FactoryClock<Boolean> clock = new FactoryClock<>(ClockSettings.DEFAULT, () -> time[0]);
        clock.setOrder(List.of(new FactoryClock.Entry<>(r, false, 5)));
        boolean[] loaded = {false};
        for (long tick = 1; tick <= 30; tick++) clock.tick(tick, anchor -> loaded[0]);
        assertEquals(List.of(5, 20), r.dts); // phase 5: ticks 5 and 25
        loaded[0] = true;
        clock.invalidateLoaded(); // the network does this on a chunk load
        clock.tick(31, anchor -> loaded[0]);
        clock.tick(32, anchor -> loaded[0]);
        assertEquals(List.of(5, 20, 6, 1), r.dts); // ticks 26-31 at once, then live
        assertEquals(0, r.window);
    }

    @Test
    void phaseGridSpreadsLinesAcrossTheStep() {
        ClockSettings s = ClockSettings.DEFAULT;
        assertEquals(20, s.nextDue(0, 0));
        assertEquals(23, s.nextDue(5, 3));
        assertEquals(23, s.nextDue(3, 3));
        assertEquals(43, s.nextDue(23, 23));
        assertEquals(0, ClockSettings.perWindow(0, 10));
        assertEquals(2, ClockSettings.perWindow(20, 10));
        assertEquals(3, ClockSettings.perWindow(20, 7));
        assertEquals(100, s.maxStepTicks());
        assertEquals(100, s.stepFor(250));
        assertEquals(150, s.droppedFor(250));
    }
}
