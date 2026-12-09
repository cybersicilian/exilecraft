package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.geo.Cells;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.SphereCells;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * The ring layout's geometry, with no biomes: cells laid on the overworld's sphere (SphereCells; docs/globe.md
 * § Generated on the sphere), each in one ring chosen from its centre's distance out from the Foundry plus a per-cell
 * offset, so ring borders follow cell edges and wander instead of drawing circles. The rings stay nominal: their radii
 * are distances out from the Foundry, which the sphere's map keeps true. Pure arithmetic on the seed, so it is
 * deterministic, thread-safe and never repeats; RingLayout adds the biomes, and tools/ring_map.py draws it.
 */
public class RingCells implements Cells {
    /**
     * Bumped when cell keys or the climate the niches sample change meaning, so a level's RingCache sites its anchors
     * again. 2: cells on the sphere (#1615). 3: climate sampled on the ball (#1614). 4: niches weigh ball area (#1639).
     */
    static final int GEOMETRY = 4;

    final long seed;
    final int cellSize;
    final SphereCells sphere;
    private final List<String> names;
    private final int[] outers;
    /** Per cell number (SphereCells): its ring. */
    private final int[] ring;
    /** The Boundary Seas past the land's circle (RingInstaller sets it with the layout), or NONE. */
    private volatile BoundarySea sea = BoundarySea.NONE;
    /**
     * Ecoregions: coarser cells on the ball, each a clump of whole ring cells (the one holding a ring cell's centre),
     * so a shared climate slot shows one biome over the whole clump (docs/biome-expansion.md).
     */
    private final SphereCells eco;
    /** Per cell number: the key of its ecoregion. */
    private final long[] ecoregion;

    /** names and outers: each ring's, innermost first; sphereRadius: see {@link #sphereFor}. Ecoregions of two cells. */
    public RingCells(long seed, int cellSize, int warp, double sphereRadius, List<String> names, int[] outers) {
        this(seed, cellSize, warp, sphereRadius, names, outers, 2 * cellSize);
    }

    /** As above, with ecoregions of about {@code ecoregionSize} blocks across on the ball. */
    public RingCells(long seed, int cellSize, int warp, double sphereRadius, List<String> names, int[] outers,
                     int ecoregionSize) {
        this.seed = seed;
        this.cellSize = cellSize;
        this.sphere = new SphereCells(seed, sphereRadius, cellSize, warp);
        this.eco = new SphereCells(Seeded.mix(seed, 0x45434F), sphereRadius, Math.max(cellSize, ecoregionSize), warp);
        this.names = List.copyOf(names);
        this.outers = outers.clone();
        this.ring = new int[sphere.count()];
        this.ecoregion = new long[sphere.count()];
        for (int n = 0; n < ring.length; n++) {
            long key = sphere.key(n);
            double[] c = sphere.centre(key);
            ecoregion[n] = eco.cellAt(c[0], c[1]);
            // Each cell nudges its own distance, so ring borders follow cell edges and wander.
            double d = Math.hypot(c[0], c[1]) + (Seeded.unit(sphere.hash(key, 3)) - 0.5) * cellSize * 0.9;
            int k = 0;
            while (k < outers.length && d >= outers[k]) {
                k++;
            }
            ring[n] = k;
        }
    }

    /**
     * The sphere the overworld maps: the Boundary Seas' (rings/overworld.json boundary_sea), else one whose south pole
     * is the last ring's rim, so the layout is laid on a ball either way.
     */
    public static double sphereFor(BoundarySea sea, int lastOuter) {
        return sea.on() ? sea.sphere() : Math.max(lastOuter, 1000) / Math.PI;
    }

    public void setSea(BoundarySea sea) {
        this.sea = sea;
    }

    @Override
    public long cellAt(int x, int z) {
        return sphere.cellAt(x, z);
    }

    @Override
    public double[] centre(long cell) {
        return sphere.centre(cell);
    }

    /** Index of the ring a cell belongs to, or ringCount() beyond the last ring (and for a key that is no cell). */
    @Override
    public int ringOf(long cell) {
        int n = sphere.numberOf(cell);
        return n < 0 ? outers.length : ring[n];
    }

    @Override
    public int ringCount() {
        return outers.length;
    }

    /** The ring's outer radius in blocks from the ring data, or -1 past the last ring (the world map draws them). */
    public int outer(int ring) {
        return ring >= 0 && ring < outers.length ? outers[ring] : -1;
    }

    /** The ring's name from the ring data ("wake"), or "beyond" past the last ring. */
    @Override
    public String ringName(int ring) {
        return ring >= 0 && ring < names.size() ? names.get(ring) : "beyond";
    }

    @Override
    public double sphereRadius() {
        return sphere.radius();
    }

    @Override
    public boolean boundarySea(double x, double z) {
        return sea.sea(x, z);
    }

    /** Sixteen points mid-sea between the land and the south pole, the first due north. */
    @Override
    public int[][] boundaryProbes() {
        BoundarySea s = sea;
        if (!s.on()) {
            return new int[0][];
        }
        double r = s.radius() + s.width() / 2.0;
        int[][] out = new int[16][];
        for (int i = 0; i < out.length; i++) {
            double a = 2 * Math.PI * i / out.length;
            out[i] = new int[] {(int) Math.round(r * Math.sin(a)), (int) Math.round(-r * Math.cos(a))};
        }
        return out;
    }

    /** Every cell of ring k, in a fixed order. */
    public List<Long> cellsInRing(int k) {
        List<Long> out = new ArrayList<>();
        for (int n = 0; n < ring.length; n++) {
            if (ring[n] == k) {
                out.add(sphere.key(n));
            }
        }
        return out;
    }

    /** A per-cell pick in [0, n). */
    int pick(long cell, int n, int salt) {
        return Seeded.index(sphere.hash(cell, salt), n);
    }

    /** The ecoregion a cell belongs to (a key of the coarser lattice), or the cell itself for a key that is no cell. */
    public long ecoregionOf(long cell) {
        int n = sphere.numberOf(cell);
        return n < 0 ? cell : ecoregion[n];
    }

    /** A per-ecoregion pick in [0, n): every cell of one ecoregion picks alike for the same salt. */
    public int ecoPick(long cell, int n, int salt) {
        return Seeded.index(eco.hash(ecoregionOf(cell), salt), n);
    }

    /** A per-cell draw in [0, 1). */
    double unit(long cell, int salt) {
        return Seeded.unit(sphere.hash(cell, salt));
    }

    /**
     * How far apart a ring's anchors for one biome stand, on the ball: an even share of the ring's middle circle among
     * perBiome of them, never under two cells.
     */
    double anchorSpacing(int k, int perBiome) {
        double r = sphere.radius();
        double mid = ((k == 0 ? 0 : outers[k - 1]) + outers[k]) / 2.0;
        return Math.max(2.0 * cellSize, Math.PI * r * Math.sin(Math.min(Math.PI, mid / r)) / perBiome);
    }

    /**
     * Up to {@code most} of the given cells, best score first (ties keep their order), each at least {@code apart}
     * from those taken before it on the ball, none scoring under {@code floor}.
     */
    public List<Long> spread(List<Long> cells, ToDoubleFunction<Long> score, int most, double apart, double floor) {
        record Site(long cell, double score) {
        }
        List<Site> sites = new ArrayList<>();
        for (long c : cells) {
            sites.add(new Site(c, score.applyAsDouble(c)));
        }
        sites.sort(Comparator.comparingDouble(Site::score).reversed());
        double limit = GlobeMap.chord2For(apart, sphere.radius());
        List<Long> chosen = new ArrayList<>();
        for (Site s : sites) {
            if (chosen.size() >= most || s.score() < floor) {
                break;
            }
            double[] p = sphere.point(s.cell());
            if (chosen.stream().allMatch(c -> GlobeMap.chord2(p, sphere.point(c)) >= limit)) {
                chosen.add(s.cell());
            }
        }
        return chosen;
    }
}
