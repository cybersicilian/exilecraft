package io.github.stainlessstasis.manifold.factory;

import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import io.github.stainlessstasis.manifold.rules.ClockStats;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * The two clocks (docs/simulation-engine.md, "Performance"). Every tick, each component whose anchor is loaded
 * steps live (dt = 1, never skipped); the rest are measured: they step on their phase grid every
 * {@link ClockSettings#stepTicks()} ticks with dt = the ticks since they last moved, round-robin, inside a fixed
 * share of the tick. When the share runs out the rest wait; their next step covers the wait, up to the catch-up cap.
 * No Minecraft types: the anchor and the loaded test are the caller's.
 *
 * @param <A> what decides whether a component is loaded (the network uses the positions it occupies)
 */
public final class FactoryClock<A> {
    public static final class Entry<A> {
        private final Steppable target;
        private final A anchor;
        private final int phase;
        private final List<Entry<A>> feeders = new ArrayList<>(1);
        private boolean started;
        private boolean measured;
        private int window = -1;
        private long lastTick;
        private long nextDue;

        public Entry(Steppable target, A anchor, int phase) {
            this.target = target;
            this.anchor = anchor;
            this.phase = phase;
        }

        /** A component that hands items to this one; while any feeder is measured, this one's buffers stretch. */
        public void addFeeder(Entry<A> feeder) {
            feeders.add(feeder);
        }

        public Steppable target() { return target; }
        public boolean isMeasured() { return measured; }
        public long lastTick() { return lastTick; }
    }

    private final LongSupplier nanoTime;
    private final ClockStats stats = new ClockStats();
    private ClockSettings settings;
    private List<Entry<A>> order = List.of();
    private int cursor = 0;
    private boolean recheck = true;
    private long nextRecheck = Long.MIN_VALUE;

    public FactoryClock(ClockSettings settings, LongSupplier nanoTime) {
        this.settings = settings;
        this.nanoTime = nanoTime;
    }

    public ClockSettings settings() { return settings; }
    public void setSettings(ClockSettings settings) { this.settings = settings; }
    public ClockStats stats() { return stats; }
    public List<Entry<A>> order() { return order; }

    /** Replaces the tick order (downstream first), keeping each surviving component's clock state. */
    public void setOrder(List<Entry<A>> next) {
        Map<Steppable, Entry<A>> previous = new IdentityHashMap<>(order.size());
        for (Entry<A> entry : order) previous.put(entry.target, entry);
        for (Entry<A> entry : next) {
            Entry<A> old = previous.get(entry.target);
            if (old == null) continue;
            entry.started = old.started;
            entry.measured = old.measured;
            entry.window = old.window;
            entry.lastTick = old.lastTick;
            entry.nextDue = old.nextDue;
        }
        order = List.copyOf(next);
        cursor = 0;
        recheck = true;
    }

    /** Asks every component's anchor again next tick (a chunk loaded or unloaded). */
    public void invalidateLoaded() {
        recheck = true;
    }

    /**
     * One tick. Anchors are asked after {@link #invalidateLoaded()} or a new order, and at least once a step in case
     * a chunk change went unreported.
     */
    public void tick(long now, Predicate<A> isLive) {
        if (recheck || now >= nextRecheck) {
            recheck = false;
            nextRecheck = now + settings.stepTicks();
            assignClocks(now, isLive);
        }

        int live = 0;
        long advanced = 0, dropped = 0;

        // Live pass: every loaded component, every tick, in order.
        for (Entry<A> entry : order) {
            if (entry.measured) continue;
            live++;
            long owed = now - entry.lastTick;
            if (owed <= 0) continue;
            int dt = settings.stepFor(owed);
            dropped += settings.droppedFor(owed);
            entry.target.step(now, dt);
            entry.lastTick = now;
        }

        // Measured pass: due components round-robin from the cursor, while the budget lasts.
        long start = nanoTime.getAsLong();
        long deadline = start + settings.budgetNanos();
        int size = order.size();
        int steps = 0, deferred = 0, nextCursor = -1;
        long backlog = 0;
        for (int i = 0; i < size; i++) {
            int index = (cursor + i) % size;
            Entry<A> entry = order.get(index);
            if (!entry.measured) continue;
            long owed = now - entry.lastTick;
            backlog = Math.max(backlog, owed);
            if (now < entry.nextDue) continue;
            // At least one step a tick, so a tiny budget slows the measured clock down but never stops it.
            if (nextCursor >= 0 || (steps > 0 && nanoTime.getAsLong() >= deadline)) {
                if (nextCursor < 0) nextCursor = index;
                deferred++;
                continue;
            }
            int dt = settings.stepFor(owed);
            advanced += dt;
            dropped += settings.droppedFor(owed);
            entry.target.step(now, dt);
            entry.lastTick = now;
            entry.nextDue = settings.nextDue(now, entry.phase);
            steps++;
        }
        if (nextCursor >= 0) cursor = nextCursor;
        long measuredNanos = nanoTime.getAsLong() - start;
        stats.recordClock(live, size - live, steps, deferred, advanced, dropped, backlog, measuredNanos);
    }

    /** Decides each component's clock from its anchor; a buffer stretches while it or a feeder is measured. */
    private void assignClocks(long now, Predicate<A> isLive) {
        for (Entry<A> entry : order) {
            boolean loaded = isLive.test(entry.anchor);
            if (!entry.started) {
                entry.started = true;
                entry.lastTick = now - 1;
                entry.measured = loaded; // forces the switch below to run once
            }
            if (loaded == entry.measured) {
                entry.measured = !loaded;
                if (entry.measured) entry.nextDue = settings.nextDue(now, entry.phase);
            }
        }
        // A buffer stretches while its component or anything feeding it is measured: items cross a clock border in
        // step-sized batches whichever side is measured.
        for (Entry<A> entry : order) {
            boolean stretched = entry.measured;
            for (int i = 0; !stretched && i < entry.feeders.size(); i++) stretched = entry.feeders.get(i).measured;
            int window = stretched ? settings.stepTicks() : 0;
            if (window != entry.window) {
                entry.window = window;
                entry.target.setMeasuredWindow(window);
            }
        }
    }
}
