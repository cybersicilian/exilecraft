package com.cybersicilian.exile.rules.world;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * World updates: pack releases that add world generation, carried to land generated before them (#1563). Each update
 * has an epoch (a number that only grows, one per release that changes worldgen), the dimensions it touches, and the
 * placed features it adds. A chunk is stamped with the newest epoch when it is generated; a chunk stamped older than
 * its dimension's newest update is stale. A stale chunk nothing ever used is generated afresh, so it gets everything
 * new (biomes, structures, features); any other stale chunk keeps its blocks and has the new features placed into it.
 * Exile Core's {@code world.update} package is the Minecraft side; docs/worldgen.md says how to write an update.
 */
public final class WorldUpdateLedger {
    /** The stamp of a chunk generated before stamping existed: its use was never recorded, so it is never regenerated. */
    public static final int UNSTAMPED = -1;
    public static final WorldUpdateLedger EMPTY = new WorldUpdateLedger(List.of());

    /**
     * A placed feature to place into kept stale chunks, only where players spent at most {@code maxInhabitedTicks}
     * (vanilla's inhabited time: ticks with a player within 128 blocks). Ores need no limit; a feature that could land
     * in a base (a vent, a boulder) takes one.
     */
    public record Replay(String feature, long maxInhabitedTicks) {
        public static final long ANYWHERE = Long.MAX_VALUE;
    }

    /**
     * One release's worldgen. {@code renameBlocks} maps a block id from a mod the release cut to the block that
     * replaces it (#1569): stale chunks have it rewritten in their stored palettes (and block entities of the same id)
     * before they load, so old builds and veins keep a block instead of a hole of air.
     */
    public record Update(int epoch, String note, Set<String> dimensions, List<Replay> replay,
                         Map<String, String> renameBlocks) {
        public Update {
            if (epoch < 1) throw new IllegalArgumentException("a world update's epoch starts at 1, not " + epoch);
            dimensions = Set.copyOf(dimensions);
            replay = List.copyOf(replay);
            renameBlocks = Map.copyOf(renameBlocks);
        }

        public Update(int epoch, String note, Set<String> dimensions, List<Replay> replay) {
            this(epoch, note, dimensions, replay, Map.of());
        }

        boolean covers(String dimension) { return dimensions.contains(dimension); }
    }

    /**
     * What a stored chunk says about itself: the epoch it was generated under ({@link #UNSTAMPED} if none), whether it
     * was ever used (it ticked, so a player had it in view or something kept it loaded, or a builder changed it), and
     * its inhabited time.
     */
    public record Stamp(int epoch, boolean settled, long inhabitedTicks) {}

    private final List<Update> updates;

    private WorldUpdateLedger(List<Update> sorted) { this.updates = sorted; }

    /** A ledger of these updates, in epoch order. Two updates may share an epoch (both apply). */
    public static WorldUpdateLedger of(Collection<Update> updates) {
        List<Update> sorted = new ArrayList<>(updates);
        sorted.sort(Comparator.comparingInt(Update::epoch));
        return new WorldUpdateLedger(List.copyOf(sorted));
    }

    public List<Update> updates() { return updates; }

    /** The newest epoch of all: what a chunk generated now is stamped with (0 before the first update). */
    public int latest() { return updates.isEmpty() ? 0 : updates.get(updates.size() - 1).epoch(); }

    /** The newest epoch among the updates to {@code dimension} (0 if none touch it). */
    public int latest(String dimension) {
        for (int i = updates.size() - 1; i >= 0; i--) if (updates.get(i).covers(dimension)) return updates.get(i).epoch();
        return 0;
    }

    /** Whether a chunk generated under {@code epoch} misses an update to its dimension. */
    public boolean stale(String dimension, int epoch) { return Math.max(epoch, 0) < latest(dimension); }

    /**
     * Whether a stored chunk is dropped so it generates afresh: stale, stamped when generated (so its use was
     * recorded), never settled, and never inhabited.
     */
    public boolean regenerates(String dimension, Stamp chunk) {
        return chunk.epoch() != UNSTAMPED && !chunk.settled() && chunk.inhabitedTicks() <= 0
                && stale(dimension, chunk.epoch());
    }

    /** The features to place into a kept stale chunk: oldest update first, each feature once. */
    public List<Replay> replays(String dimension, Stamp chunk) {
        int after = Math.max(chunk.epoch(), 0);
        Map<String, Replay> out = new LinkedHashMap<>();
        for (Update u : updates) {
            if (u.epoch() <= after || !u.covers(dimension)) continue;
            for (Replay r : u.replay()) if (chunk.inhabitedTicks() <= r.maxInhabitedTicks()) out.putIfAbsent(r.feature(), r);
        }
        return List.copyOf(out.values());
    }

    /**
     * The block renames a stored chunk stamped {@code epoch} still needs: every update to its dimension after the
     * stamp, applied in epoch order and chained, so a block renamed twice goes straight to its last name and a
     * rename undone later is no rename at all. Empty when the chunk has none to take.
     */
    public Map<String, String> renames(String dimension, int epoch) {
        int after = Math.max(epoch, 0);
        Map<String, String> out = new LinkedHashMap<>();
        for (Update u : updates) {
            if (u.epoch() <= after || !u.covers(dimension) || u.renameBlocks().isEmpty()) continue;
            Map<String, String> step = u.renameBlocks(); // one update's renames apply all at once
            out.replaceAll((from, to) -> step.getOrDefault(to, to));
            step.forEach(out::putIfAbsent);
        }
        out.entrySet().removeIf(e -> e.getKey().equals(e.getValue()));
        return Map.copyOf(out);
    }
}
