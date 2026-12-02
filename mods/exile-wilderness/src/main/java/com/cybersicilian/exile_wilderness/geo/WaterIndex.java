package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

/**
 * Streams, rivers and lakes. The drainage plan's own (PlannedWater) are asked first; then rivers and lakes are traced
 * on demand and indexed by 256-block tile. A traced river is a connected run of river columns; a traced lake is a run
 * of still water that closes under the lake cap (a bigger run is open sea, kept unnamed so the trace isn't repeated).
 * Each traced body's id is the smallest key of its run, so its name doesn't depend on where it was found.
 */
final class WaterIndex {
    private static final int TILE = 32;

    private final long seed;
    private final Cells cells;
    private final Terrain terrain;
    private final Voices voices;
    private final NameBook names;
    private final Geography.Config config;
    private final Executor executor;
    private final PlannedWater planned;
    private final Map<Long, WaterBody> byId = new ConcurrentHashMap<>();
    private final Map<Long, List<WaterBody>> byTile = new ConcurrentHashMap<>();
    private final Set<Long> pending = ConcurrentHashMap.newKeySet();

    WaterIndex(long seed, Cells cells, Terrain terrain, Voices voices, Geography.Config config, Executor executor,
               PlannedWater planned, NameBook names) {
        this.seed = seed;
        this.cells = cells;
        this.terrain = terrain;
        this.voices = voices;
        this.names = names;
        this.config = config;
        this.executor = executor;
        this.planned = planned;
    }

    /** The named body of water at (x, z): the plan's, else the column's own ground decides river or still water. */
    WaterBody at(int x, int z, boolean wait) {
        WaterBody plan = planned.at(x, z);
        if (plan != null) {
            return plan;
        }
        Ground here = terrain.ground(x, z);
        if (!here.water()) {
            return null;
        }
        int step = config.waterStep();
        int gx = Math.floorDiv(x + step / 2, step);
        int gz = Math.floorDiv(z + step / 2, step);
        // The column may be water while the nearest grid point isn't (a river's edge): try the grid points round it.
        for (int d = 0; d < 10; d++) {
            int ax = gx + (d == 0 ? 0 : (d - 1) % 3 - 1);
            int az = gz + (d == 0 ? 0 : (d - 1) / 3 - 1);
            if (terrain.ground(ax * step, az * step) != here) {
                continue;
            }
            WaterBody b = body(ax, az, here, wait);
            return b == null || b.kind() == WaterBody.Kind.SEA ? null : b;
        }
        return null;
    }

    /** The nearest body of the kind within radius: the plan's or a traced one, whichever is nearer. */
    WaterBody near(int x, int z, WaterBody.Kind kind, int radius) {
        WaterBody plan = planned.near(x, z, kind, radius);
        if (kind == WaterBody.Kind.STREAM) {
            return plan; // only the plan has streams
        }
        WaterBody traced = traced(x, z, kind, radius);
        if (plan == null || traced == null) {
            return plan == null ? traced : plan;
        }
        return plan.distance(x, z) <= traced.distance(x, z) ? plan : traced;
    }

    /** The nearest traced body of the kind within radius, scanning outward in rings of grid points. */
    private WaterBody traced(int x, int z, WaterBody.Kind kind, int radius) {
        Ground want = kind == WaterBody.Kind.RIVER ? Ground.RIVER : Ground.OCEAN;
        int step = config.waterStep() * 2;
        for (int r = 0; r <= radius; r += step) {
            for (int i = -r; i <= r; i += step) {
                for (int side = 0; side < 4; side++) {
                    int px = x + (side < 2 ? i : (side == 2 ? -r : r));
                    int pz = z + (side < 2 ? (side == 0 ? -r : r) : i);
                    if (terrain.ground(px, pz) != want) {
                        continue;
                    }
                    WaterBody b = at(px, pz, true);
                    if (b != null && b.kind() == kind) {
                        return b;
                    }
                }
                if (r == 0) {
                    break;
                }
            }
        }
        return null;
    }

    List<WaterBody> within(int cx, int cz, int radius) {
        Map<Long, WaterBody> found = new LinkedHashMap<>();
        for (WaterBody b : planned.within(cx, cz, radius)) {
            found.put(b.id(), b);
        }
        int step = 32;
        for (int x = cx - radius; x <= cx + radius; x += step) {
            for (int z = cz - radius; z <= cz + radius; z += step) {
                if ((long) (x - cx) * (x - cx) + (long) (z - cz) * (z - cz) > (long) radius * radius) {
                    continue;
                }
                WaterBody b = at(x, z, true);
                if (b != null) {
                    found.putIfAbsent(b.id(), b);
                }
            }
        }
        List<WaterBody> out = new ArrayList<>(found.values());
        out.sort(Comparator.comparingDouble(b -> Math.hypot(b.x() - cx, b.z() - cz)));
        return out;
    }

    /** The indexed body holding grid point (gx, gz), tracing it first if need be (or starting the trace, if not waiting). */
    private WaterBody body(int gx, int gz, Ground ground, boolean wait) {
        long key = Seeded.pack(gx, gz);
        long tile = Seeded.pack(Math.floorDiv(gx, TILE), Math.floorDiv(gz, TILE));
        for (WaterBody b : byTile.getOrDefault(tile, List.of())) {
            if (Arrays.binarySearch(b.samples(), key) >= 0) {
                return b;
            }
        }
        if (wait) {
            return trace(gx, gz, ground);
        }
        if (pending.add(tile)) {
            executor.execute(() -> {
                try {
                    trace(gx, gz, ground);
                } finally {
                    pending.remove(tile);
                }
            });
        }
        return null;
    }

    private WaterBody trace(int gx, int gz, Ground ground) {
        int step = config.waterStep();
        boolean river = ground == Ground.RIVER;
        Flood.Run run = Flood.fill(gx, gz, (x, z) -> terrain.ground(x * step, z * step) == ground,
                river ? config.riverCap() : config.lakeCap());
        WaterBody.Kind kind = river ? WaterBody.Kind.RIVER : run.closed() ? WaterBody.Kind.LAKE : WaterBody.Kind.SEA;
        int ix = Seeded.unpackX(run.id()) * step;
        int iz = Seeded.unpackZ(run.id()) * step;
        long h = Seeded.hash(seed, ix, iz, 0x3A7E + kind.ordinal());
        Voice voice = voices.forRing(cells.ringName(cells.ringOf(cells.cellAt(ix, iz))), h);
        // Open sea is never named; a river or lake claims its name in the world's register.
        NameBook.Named named = kind == WaterBody.Kind.SEA ? new NameBook.Named(voice.word("stem", Seeded.mix(h, 1)), "")
                : names.claim("water:" + run.id() + ":" + kind.id, voices.draws(voice, kind.id, h));
        String stem = named.stem();
        String name = named.name();
        long mid = run.keys()[run.keys().length / 2];
        WaterBody made = new WaterBody(kind, run.id(), voice.id(), stem, name, step, run.keys(), run.closed(),
                Seeded.unpackX(mid) * step, Seeded.unpackZ(mid) * step, run.keys().length * step / 2);
        WaterBody had = byId.putIfAbsent(run.id(), made);
        if (had != null) {
            return had;
        }
        Set<Long> tiles = new HashSet<>();
        for (long k : run.keys()) {
            tiles.add(Seeded.pack(Math.floorDiv(Seeded.unpackX(k), TILE), Math.floorDiv(Seeded.unpackZ(k), TILE)));
        }
        for (long t : tiles) {
            byTile.computeIfAbsent(t, x -> new CopyOnWriteArrayList<>()).add(made);
        }
        return made;
    }
}
