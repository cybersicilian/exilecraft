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
 * The land's pieces (Landmass), traced on demand and indexed by 2,048-block tile, as WaterIndex does the water. Only
 * the sea parts land: rivers and shores are land, so a river doesn't cut an island in two. A piece is traced on the
 * coarse grid (landmass.step, 64 blocks) when a coarse point joined to the column by dry land is near; an islet the
 * coarse grid misses is traced on the fine one (islet_step). On the 2026-12-01 export of seed 7345393490440590965 the
 * land came to 30% of the disc in 3 lands (43, 21 and 15 km2), 5 islands, 15 isles, 47 islets and some hundreds of
 * skerries; the biggest trace is about 10,000 coarse samples.
 */
final class LandIndex {
    private static final int TILE = 2048;
    /** How finely the line from a column to a grid point is checked for sea. */
    private static final int JOIN_STEP = 8;

    private final long seed;
    private final Cells cells;
    private final Terrain terrain;
    private final Voices voices;
    private final NameBook names;
    private final Landmass.Config config;
    private final Executor executor;
    private final Map<String, Landmass> byKey = new ConcurrentHashMap<>();
    private final Map<Long, List<Landmass>> byTile = new ConcurrentHashMap<>();
    private final Set<Long> pending = ConcurrentHashMap.newKeySet();

    LandIndex(long seed, Cells cells, Terrain terrain, Voices voices, Landmass.Config config, Executor executor,
              NameBook names) {
        this.seed = seed;
        this.cells = cells;
        this.terrain = terrain;
        this.voices = voices;
        this.names = names;
        this.config = config;
        this.executor = executor;
    }

    /** The land at (x, z), or null on the sea (or a speck under the fine grid); null too while a trace runs, if not waiting. */
    Landmass at(int x, int z, boolean wait) {
        if (sea(x, z)) {
            return null;
        }
        int[] coarse = reach(x, z, config.step());
        if (coarse != null) {
            return body(coarse[0], coarse[1], config.step(), config.cap(), wait);
        }
        int[] fine = reach(x, z, config.isletStep());
        return fine == null ? null : body(fine[0], fine[1], config.isletStep(), config.isletCap(), wait);
    }

    /** Every piece of land with a coarse sample within radius of (cx, cz), nearest middle first. */
    List<Landmass> within(int cx, int cz, int radius) {
        Map<String, Landmass> found = new LinkedHashMap<>();
        int step = config.step();
        for (int gx = Math.floorDiv(cx - radius, step); gx * step <= cx + radius; gx++) {
            for (int gz = Math.floorDiv(cz - radius, step); gz * step <= cz + radius; gz++) {
                long dx = gx * (long) step - cx;
                long dz = gz * (long) step - cz;
                if (dx * dx + dz * dz <= (long) radius * radius && !sea(gx * step, gz * step)) {
                    Landmass l = body(gx, gz, step, config.cap(), true);
                    if (l != null) {
                        found.putIfAbsent(l.key(), l);
                    }
                }
            }
        }
        List<Landmass> out = new ArrayList<>(found.values());
        out.sort(Comparator.comparingDouble(l -> Math.hypot(l.x() - cx, l.z() - cz)));
        return out;
    }

    /** The grid point at this step nearest (x, z) that is land joined to it by land, or null. */
    private int[] reach(int x, int z, int step) {
        int gx = Math.floorDiv(x + step / 2, step);
        int gz = Math.floorDiv(z + step / 2, step);
        List<int[]> round = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                round.add(new int[] {gx + dx, gz + dz});
            }
        }
        round.sort(Comparator.comparingLong(p -> sq(p[0] * (long) step - x) + sq(p[1] * (long) step - z)));
        for (int[] p : round) {
            if (!sea(p[0] * step, p[1] * step) && joined(x, z, p[0] * step, p[1] * step)) {
                return p;
            }
        }
        return null;
    }

    /** Whether the straight line between two columns is land all the way. */
    private boolean joined(int x0, int z0, int x1, int z1) {
        int n = (int) Math.ceil(Math.hypot(x1 - x0, z1 - z0) / JOIN_STEP);
        for (int i = 1; i < n; i++) {
            if (sea(x0 + (x1 - x0) * i / n, z0 + (z1 - z0) * i / n)) {
                return false;
            }
        }
        return true;
    }

    private boolean sea(int x, int z) {
        return terrain.ground(x, z) == Ground.OCEAN;
    }

    private static long sq(long v) {
        return v * v;
    }

    private static long tileOf(int bx, int bz) {
        return Seeded.pack(Math.floorDiv(bx, TILE), Math.floorDiv(bz, TILE));
    }

    /** The indexed land holding grid point (gx, gz) at this step, tracing it first if need be (or starting the trace). */
    private Landmass body(int gx, int gz, int step, int cap, boolean wait) {
        long key = Seeded.pack(gx, gz);
        long tile = tileOf(gx * step, gz * step);
        for (Landmass l : byTile.getOrDefault(tile, List.of())) {
            if (l.step() == step && Arrays.binarySearch(l.samples(), key) >= 0) {
                return l;
            }
        }
        if (wait) {
            return trace(gx, gz, step, cap);
        }
        long job = tile * 31 + step;
        if (pending.add(job)) {
            executor.execute(() -> {
                try {
                    trace(gx, gz, step, cap);
                } finally {
                    pending.remove(job);
                }
            });
        }
        return null;
    }

    private Landmass trace(int gx, int gz, int step, int cap) {
        Flood.Run run = Flood.fill(gx, gz, (x, z) -> !sea(x * step, z * step), cap);
        if (run.size() == 0) {
            return null;
        }
        int ix = Seeded.unpackX(run.id()) * step;
        int iz = Seeded.unpackZ(run.id()) * step;
        String key = step + ":" + ix + "," + iz;
        Landmass had = byKey.get(key);
        if (had != null) {
            return had;
        }
        double mx = 0;
        double mz = 0;
        for (long k : run.keys()) {
            mx += Seeded.unpackX(k);
            mz += Seeded.unpackZ(k);
        }
        mx /= run.size();
        mz /= run.size();
        long mid = run.keys()[0];
        double best = Double.POSITIVE_INFINITY;
        for (long k : run.keys()) { // the sample nearest the middle, so a crescent's label stands on it
            double d = Math.hypot(Seeded.unpackX(k) - mx, Seeded.unpackZ(k) - mz);
            if (d < best) {
                best = d;
                mid = k;
            }
        }
        int x = Seeded.unpackX(mid) * step;
        int z = Seeded.unpackZ(mid) * step;
        Landmass.Size size = config.sizeOf(run.size() * (double) step * step / 1e6);
        long h = Seeded.hash(seed, ix, iz, 0x1A4D);
        Voice voice = voices.forRing(cells.ringName(cells.ringOf(cells.cellAt(x, z))), h);
        NameBook.Named named = names.claim("land:" + key + ":" + size.form(), voices.draws(voice, size.form(), h));
        Landmass made = new Landmass(key, size, voice.id(), named.stem(), named.name(), step, run.keys(), run.closed(), x, z);
        had = byKey.putIfAbsent(key, made);
        if (had != null) {
            return had;
        }
        Set<Long> tiles = new HashSet<>();
        for (long k : run.keys()) {
            tiles.add(tileOf(Seeded.unpackX(k) * step, Seeded.unpackZ(k) * step));
        }
        for (long t : tiles) {
            byTile.computeIfAbsent(t, k -> new CopyOnWriteArrayList<>()).add(made);
        }
        return made;
    }
}
