package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionKind.Sample;
import java.util.ArrayList;
import java.util.List;

/**
 * The region lattice: a coarse jittered grid of sites laid over the map's cells. Each cell joins the site nearest
 * its centre, within its own ring, so a region is a clump of whole cells (its edge is where the biomes change) and
 * never crosses a ring border. A region's terrain is read from a grid of probes over its cells.
 */
public final class Regions {
    private final long seed;
    private final Cells cells;
    private final int size;
    private final int grid;

    /** size: blocks between region sites (about a kilometre); grid: probes per side over a site's reach. */
    public Regions(long seed, Cells cells, int size, int grid) {
        this.seed = seed;
        this.cells = cells;
        this.size = size;
        this.grid = Math.max(3, grid);
    }

    public Cells cells() {
        return cells;
    }

    public int size() {
        return size;
    }

    public Region.Key keyAt(int x, int z) {
        long cell = cells.cellAt(x, z);
        double[] c = cells.centre(cell);
        int bx = Math.floorDiv((int) Math.floor(c[0]), size);
        int bz = Math.floorDiv((int) Math.floor(c[1]), size);
        int best = 0;
        int bestZ = 0;
        double bestD = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                double[] s = site(bx + dx, bz + dz);
                double d = (s[0] - c[0]) * (s[0] - c[0]) + (s[1] - c[1]) * (s[1] - c[1]);
                if (d < bestD) {
                    bestD = d;
                    best = bx + dx;
                    bestZ = bz + dz;
                }
            }
        }
        return new Region.Key(best, bestZ, cells.ringOf(cell));
    }

    public double[] site(int sx, int sz) {
        return new double[] {
                (sx + 0.15 + 0.7 * Seeded.unit(Seeded.hash(seed, sx, sz, 101))) * size,
                (sz + 0.15 + 0.7 * Seeded.unit(Seeded.hash(seed, sx, sz, 102))) * size};
    }

    /** The region's probes: a grid over its site's reach, keeping the points that fall in it (finer if none do). */
    public List<Sample> samples(Region.Key key, Terrain terrain) {
        List<Sample> out = probe(key, terrain, grid);
        return out.isEmpty() ? probe(key, terrain, grid * 2 + 1) : out;
    }

    private List<Sample> probe(Region.Key key, Terrain terrain, int n) {
        double[] s = site(key.sx(), key.sz());
        List<Sample> out = new ArrayList<>();
        double step = 2.0 * size / (n - 1);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = (int) Math.round(s[0] - size + i * step);
                int z = (int) Math.round(s[1] - size + j * step);
                if (keyAt(x, z).equals(key)) {
                    out.add(new Sample(x, z, terrain.height(x, z), terrain.ground(x, z)));
                }
            }
        }
        return out;
    }

    /** Builds a region: its kind from its terrain, its name in its ring's voice, and its highest point if high. */
    public Region build(Region.Key key, Terrain terrain, Voices voices) {
        List<Sample> samples = samples(key, terrain);
        RegionKind kind = RegionKind.classify(samples, terrain.seaLevel());
        long h = Seeded.hash(seed, key.sx(), key.sz(), 0x4E61 + key.ring() * 131);
        Voice voice = voices.forRing(cells.ringName(key.ring()), h);
        String stem = voice.word("stem", Seeded.mix(h, 1));
        String name = voices.name(voice, kind.id, stem, Seeded.mix(h, 2));
        long sx = 0;
        long sz = 0;
        int n = 0;
        Sample top = null;
        for (Sample s : samples) {
            if (s.ground().water() && kind != RegionKind.SEA) {
                continue;
            }
            sx += s.x();
            sz += s.z();
            n++;
            if (!s.ground().water() && (top == null || s.height() > top.height())) {
                top = s;
            }
        }
        double[] site = site(key.sx(), key.sz());
        int cx = n == 0 ? (int) site[0] : (int) (sx / n);
        int cz = n == 0 ? (int) site[1] : (int) (sz / n);
        Region.Peak peak = null;
        if (top != null && (kind.high() || top.height() >= terrain.seaLevel() + 70)) {
            peak = climb(key, terrain, top, voices, voice, stem, Seeded.mix(h, 3));
        }
        return new Region(key, kind, voice.id(), stem, name, cx, cz, peak);
    }

    /** Walks uphill from the highest probe in shrinking steps, staying in the region, and names the top. */
    private Region.Peak climb(Region.Key key, Terrain terrain, Sample from, Voices voices, Voice voice, String stem, long h) {
        int x = from.x();
        int z = from.z();
        int y = from.height();
        for (int step = size / 16; step >= 4; step /= 2) {
            boolean moved = true;
            for (int guard = 0; moved && guard < 8; guard++) {
                moved = false;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = x + dx * step;
                        int nz = z + dz * step;
                        if ((dx | dz) == 0 || !keyAt(nx, nz).equals(key)) {
                            continue;
                        }
                        int ny = terrain.height(nx, nz);
                        if (ny > y) {
                            x = nx;
                            z = nz;
                            y = ny;
                            moved = true;
                        }
                    }
                }
            }
        }
        // Half the peaks share their region's stem (Greywether Pike on the Greywether Fells), half have their own.
        String own = Seeded.unit(h) < 0.5 ? stem : voice.word("stem", Seeded.mix(h, 9));
        return new Region.Peak(Voice.capitalise(voices.name(voice, "peak", own, Seeded.mix(h, 10))), x, y, z);
    }
}
