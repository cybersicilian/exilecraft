package io.github.stainlessstasis.manifold.adapter;

import io.github.stainlessstasis.manifold.rules.RateMeter;
import net.minecraft.core.GlobalPos;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One engine edge (a container or a grid interface) that a foreign machine has used (#1144). While the foreign mod
 * runs there, every crossing is counted into a {@link RateMeter} per flow. When it stops (its chunk no longer ticks
 * block entities), the meters freeze into the edge's <b>record</b>: per-tick rates the adapted line replays. When it
 * runs again, the meters start afresh and the record is replaced at the next stop, unless that watch was too short to
 * mean anything ({@link #MIN_OBSERVED_TICKS}), when the old record stands.
 */
public final class ForeignEdge {
    /** Five seconds: a chunk loaded for less (a player passing) keeps the record it had. */
    public static final long MIN_OBSERVED_TICKS = 100;

    private final GlobalPos pos;
    private final Map<Flow, RateMeter> meters = new LinkedHashMap<>();
    private Map<Flow, Double> record;
    // Measured rates can change order. Fractions belong to a specific good and direction at this edge.
    private final Map<Flow, Double> fractions = new LinkedHashMap<>();

    double remainder(Flow flow) { return fractions.getOrDefault(flow, 0d); }

    void remember(Flow flow, double fraction) {
        if (fraction > 0 && record.containsKey(flow)) fractions.put(flow, fraction);
        else fractions.remove(flow);
    }

    private long watchStart;
    private boolean running;

    ForeignEdge(GlobalPos pos, Map<Flow, Double> record, boolean running, long now) {
        this.pos = pos;
        this.record = Map.copyOf(record);
        this.running = running;
        this.watchStart = now;
    }

    public GlobalPos pos() { return pos; }
    public boolean running() { return running; }

    /** The frozen rates per tick that the adapted line replays. */
    public Map<Flow, Double> record() { return record; }

    void add(Flow flow, double amount, long now) {
        if (!running || amount <= 0) return;
        meters.computeIfAbsent(flow, unused -> new RateMeter(watchStart)).add(now, amount);
    }

    /** The foreign mod runs here again: watch afresh. */
    void start(long now) {
        running = true;
        watchStart = now;
        meters.clear();
    }

    /** The foreign mod stopped here: freeze what was seen. Returns whether the record changed. */
    boolean stop(long now) {
        running = false;
        Map<Flow, Double> seen = measured(now);
        if (seen == null || seen.equals(record)) return false;
        record = seen;
        fractions.keySet().retainAll(record.keySet());
        return true;
    }

    /** What a save should keep: the running meters if they have seen enough, else the record. */
    Map<Flow, Double> recordForSave(long now) {
        Map<Flow, Double> seen = running ? measured(now) : null;
        return seen != null ? seen : record;
    }

    private Map<Flow, Double> measured(long now) {
        if (now - watchStart < MIN_OBSERVED_TICKS) return null;
        Map<Flow, Double> rates = new LinkedHashMap<>();
        meters.forEach((flow, meter) -> {
            double rate = meter.perTick(now);
            if (rate > 0) rates.put(flow, rate);
        });
        return Map.copyOf(rates);
    }
}
