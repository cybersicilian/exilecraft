package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.geo.WaterIndex.Start;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The water lookups a survey will make, worked out ahead on many threads (RegionFeatures.prepare), so that its in-order
 * pass, which names the water, finds the terrain already read. Only pure work is done ahead: where each column's trace
 * would start, and the run a trace from there takes (Flood.fill). Naming a body (NameBook claims first come, first
 * served) and indexing it stay with WaterIndex, in the order the survey asks, so the answers are the same as asking one
 * by one on one thread.
 *
 * <p>A run found ahead stands in for a trace only where it is the very run that trace would take: one from the same
 * start, or a closed one holding the start (a closed run is all of its water, whichever point it is filled from). A
 * capped run (a long river past the cap) depends on where it starts, so it only spares filling again from points it
 * already holds. No Minecraft types.
 */
final class WaterAhead {
    /** Grid points a side of the tiles runs are kept by. */
    private static final int TILE = 32;

    private record Fill(Ground ground, Flood.Run run) {
    }

    private final WaterIndex water;
    private record Lookup(Watercourses plan, Watercourses.Ref ref) {}
    private final Map<Long, Lookup> planned = new ConcurrentHashMap<>();

    WaterBody planned(PlannedWater source, int x, int z) {
        Lookup hit = planned.get(Seeded.pack(x, z));
        if (hit == null || hit.plan() != source.current()) return source.at(x,z);
        return hit.ref() == null ? null : source.named(hit.plan(), hit.ref());
    }
    private final Map<Long, Optional<Start>> starts = new ConcurrentHashMap<>();
    private final Memo<Start, Flood.Run> fills = new Memo<>();
    private final Map<Start, Flood.Run> filled = new ConcurrentHashMap<>();
    private final Map<Long, List<Fill>> byTile = new ConcurrentHashMap<>();

    WaterAhead(WaterIndex water) {
        this.water = water;
    }

    /**
     * Works out ahead what a lookup of the water at (x, z) will need: where its trace starts and, unless a body already
     * indexed or a run already filled holds that point, the run. Safe on any thread; claims no name.
     */
    void warm(int x, int z) {
        Watercourses plan = water.plan().current();
        Lookup lookup = planned.computeIfAbsent(Seeded.pack(x,z),
                k -> new Lookup(plan, plan == null ? null : plan.at(x,z,PlannedWater.MARGIN)));
        if (lookup.ref() != null) {
            return; // the plan answers, and naming it is the in-order pass's
        }
        Start s = start(x, z);
        if (s == null || water.indexed(s) || holding(s, false) != null) {
            return;
        }
        fills.get(s, this::fill);
    }

    /** Where a trace of the water at (x, z) starts (WaterIndex.start), read once. */
    Start start(int x, int z) {
        long key = Seeded.pack(x, z);
        Optional<Start> s = starts.get(key);
        if (s == null) {
            s = Optional.ofNullable(water.start(x, z));
            starts.putIfAbsent(key, s);
        }
        return s.orElse(null);
    }

    /** The run a trace from the start takes, when it was filled ahead; null when it must be filled now. */
    Flood.Run run(Start s) {
        Flood.Run r = filled.get(s);
        return r != null ? r : holding(s, true);
    }

    private Flood.Run fill(Start s) {
        Flood.Run r = water.fill(s);
        filled.put(s, r);
        if (r.size() > 0) {
            for (long t : Arrays.stream(r.keys()).map(k -> tile(Seeded.unpackX(k), Seeded.unpackZ(k))).distinct().toArray()) {
                byTile.computeIfAbsent(t, k -> new CopyOnWriteArrayList<>()).add(new Fill(s.ground(), r));
            }
        }
        return r;
    }

    /** A run filled ahead on the start's ground that holds its point: closed ones only when it must stand in for a trace. */
    private Flood.Run holding(Start s, boolean closedOnly) {
        long key = Seeded.pack(s.gx(), s.gz());
        for (Fill f : byTile.getOrDefault(tile(s.gx(), s.gz()), List.of())) {
            if (f.ground() == s.ground() && (f.run().closed() || !closedOnly) && Arrays.binarySearch(f.run().keys(), key) >= 0) {
                return f.run();
            }
        }
        return null;
    }

    private static long tile(int gx, int gz) {
        return Seeded.pack(Math.floorDiv(gx, TILE), Math.floorDiv(gz, TILE));
    }
}
