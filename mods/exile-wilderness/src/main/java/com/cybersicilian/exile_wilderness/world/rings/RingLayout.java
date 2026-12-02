package com.cybersicilian.exile_wilderness.world.rings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.cybersicilian.exile_wilderness.geo.Cells;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * The resolved ring layout for one world: rings of land and mountain biomes around the Sunken Foundry, Voronoi cells
 * that carry the ring borders and the replacements, and anchor cells that guarantee each ring's gating biomes appear.
 *
 * <p>All the geometry is pure arithmetic on (seed, x, z), so it is deterministic, thread-safe and never repeats: every
 * cell's jitter, ring offset and pick come from a hash of its own coordinates.
 */
public final class RingLayout implements Cells {
    /**
     * One ring: its outer radius in blocks, the land and mountain biomes it introduces, and the ones it guarantees
     * (anchor cells). Only a biome that gates content (a boss, a landmark's site, a material found nowhere else) needs
     * a guarantee; the rest appear wherever the climate map puts them, and may not appear at all inside the border.
     */
    public record Ring(String name, int outer, List<Holder<Biome>> land, List<Holder<Biome>> mountain,
                       List<Holder<Biome>> guaranteed) {
    }

    final long seed;
    final int cellSize;
    final int warp;
    final List<Ring> rings;

    /** The rings, inside out. */
    public List<Ring> rings() {
        return rings;
    }

    /** For ring k: every biome a ring up to k introduces, plus unlisted biomes once k reaches unlistedFrom. */
    final List<Set<Holder<Biome>>> allowed = new ArrayList<>();
    final Set<Holder<Biome>> listed = new HashSet<>();
    /** Every ring's guaranteed biomes: the ones that gate content, so they never appear before their ring. */
    final Set<Holder<Biome>> gating = new HashSet<>();
    /**
     * Biomes the pack has taken out of the overworld (the ring data's {@code retired}): swapped for a climate stand-in
     * in every ring, like a gating biome that no ring allows. Mushroom fields went this way when the Foxfire Hollows
     * took their place underground (docs/biomes.md).
     */
    final Set<Holder<Biome>> retired = new HashSet<>();
    final int unlistedFrom;
    final int anchorsPerBiome;
    /** Cell key -> the guaranteed biome that cell shows. */
    final Map<Long, Anchor> anchors = new HashMap<>();
    /** Anchors that no cell's climate suited, so they cover their cell regardless (logged by RingInstaller). */
    final List<Anchor> forced = new ArrayList<>();

    /**
     * A guaranteed biome's cell. It takes the columns of its own kind whose climate it fits; a forced anchor (no cell in
     * its ring suited it, so it went to the nearest miss) takes every column of its kind that doesn't break snow.
     */
    public record Anchor(Holder<Biome> biome, boolean forced) {
    }

    /** How well a cell's natural ground suits a biome: the share of its sampled columns the biome fits, 0 to 1. */
    @FunctionalInterface
    public interface Suitability {
        double of(long cell, Holder<Biome> biome);
    }

    /** Below this share a cell doesn't suit a guaranteed biome. */
    static final double SUITS = 0.2;

    RingLayout(long seed, int cellSize, int warp, int unlistedFrom, int anchorsPerBiome, List<Ring> rings) {
        this.seed = seed;
        this.cellSize = cellSize;
        this.warp = warp;
        this.rings = List.copyOf(rings);
        this.unlistedFrom = unlistedFrom;
        this.anchorsPerBiome = anchorsPerBiome;
        Set<Holder<Biome>> soFar = new HashSet<>();
        for (Ring r : rings) {
            soFar.addAll(r.land());
            soFar.addAll(r.mountain());
            allowed.add(Set.copyOf(soFar));
            gating.addAll(r.guaranteed());
        }
        listed.addAll(soFar);
    }

    /**
     * Sites each ring's guaranteed biomes in the cells of that ring whose climate and ground suit them best, spread
     * apart round the ring. A biome no cell suits is forced onto its best cell, so the guarantee always holds.
     */
    void placeAnchors(Suitability fit) {
        for (int k = 0; k < rings.size(); k++) {
            Ring r = rings.get(k);
            if (r.guaranteed().isEmpty()) {
                continue;
            }
            List<Long> cells = cellsInRing(k);
            int inner = k == 0 ? 0 : rings.get(k - 1).outer();
            double minSep = Math.max(2.0 * cellSize, Math.PI * (inner + r.outer()) / 2 / anchorsPerBiome);
            for (Holder<Biome> b : r.guaranteed()) {
                record Site(long cell, double score) {
                }
                List<Site> sites = new ArrayList<>();
                int salt = b.unwrapKey().map(key -> key.location().toString().hashCode()).orElse(0);
                for (long c : cells) {
                    if (!anchors.containsKey(c)) {
                        // A small per-seed jitter, so equally good cells take turns between seeds.
                        sites.add(new Site(c, fit.of(c, b) + 0.05 * unit(hash(seed, (int) (c >> 32), (int) c, salt))));
                    }
                }
                sites.sort((x, y) -> Double.compare(y.score(), x.score()));
                List<Long> chosen = new ArrayList<>();
                for (Site s : sites) {
                    if (chosen.size() >= anchorsPerBiome || s.score() < SUITS) {
                        break;
                    }
                    if (chosen.stream().allMatch(c -> apart(c, s.cell(), minSep))) {
                        chosen.add(s.cell());
                    }
                }
                if (chosen.isEmpty() && !sites.isEmpty()) {
                    Anchor a = new Anchor(b, true);
                    anchors.put(sites.get(0).cell(), a);
                    forced.add(a);
                }
                chosen.forEach(c -> anchors.put(c, new Anchor(b, false)));
            }
        }
    }

    /** Every cell of ring k, in a fixed order. */
    List<Long> cellsInRing(int k) {
        int reach = rings.get(k).outer() / cellSize + 2;
        List<Long> out = new ArrayList<>();
        for (int cx = -reach; cx <= reach; cx++) {
            for (int cz = -reach; cz <= reach; cz++) {
                long c = pack(cx, cz);
                if (ringOf(c) == k) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    private boolean apart(long a, long b, double minSep) {
        double[] p = centre(a);
        double[] q = centre(b);
        return Math.hypot(p[0] - q[0], p[1] - q[1]) >= minSep;
    }

    /** Index of the ring a cell belongs to, or rings.size() beyond the last ring (no limits there). */
    @Override
    public int ringOf(long cell) {
        int cx = (int) (cell >> 32);
        int cz = (int) cell;
        double[] c = centre(cx, cz);
        // Each cell nudges its own distance, so ring borders follow cell edges and wander instead of drawing circles.
        double d = Math.sqrt(c[0] * c[0] + c[1] * c[1]) + (unit(hash(seed, cx, cz, 3)) - 0.5) * cellSize * 0.9;
        for (int k = 0; k < rings.size(); k++) {
            if (d < rings.get(k).outer()) {
                return k;
            }
        }
        return rings.size();
    }

    /** The Voronoi cell (packed cx, cz) that owns the column at (x, z), after the border warp. */
    @Override
    public long cellAt(int x, int z) {
        double px = x + warp * smooth(x, z, 11);
        double pz = z + warp * smooth(x, z, 13);
        int bx = Math.floorDiv((int) Math.floor(px), cellSize);
        int bz = Math.floorDiv((int) Math.floor(pz), cellSize);
        long best = 0;
        double bestD = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                double[] c = centre(bx + dx, bz + dz);
                double d = (c[0] - px) * (c[0] - px) + (c[1] - pz) * (c[1] - pz);
                if (d < bestD) {
                    bestD = d;
                    best = pack(bx + dx, bz + dz);
                }
            }
        }
        return best;
    }

    /** A per-cell pick in [0, n). */
    int pick(long cell, int n, int salt) {
        return (int) Math.floorMod(hash(seed, (int) (cell >> 32), (int) cell, salt), (long) n);
    }

    @Override
    public double[] centre(long cell) {
        return centre((int) (cell >> 32), (int) cell);
    }

    @Override
    public int ringCount() {
        return rings.size();
    }

    /** The ring's outer radius in blocks from the ring data, or -1 past the last ring (the world map draws them). */
    public int outer(int ring) {
        return ring >= 0 && ring < rings.size() ? rings.get(ring).outer() : -1;
    }

    /** The Boundary Seas past the land's circle (RingInstaller sets it with the layout), or NONE. */
    private volatile BoundarySea sea = BoundarySea.NONE;

    void setSea(BoundarySea sea) {
        this.sea = sea;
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

    /** The ring's name from the ring data ("wake"), or "beyond" past the last ring. */
    @Override
    public String ringName(int ring) {
        return ring >= 0 && ring < rings.size() ? rings.get(ring).name() : "beyond";
    }

    double[] centre(int cx, int cz) {
        return new double[] {
                (cx + 0.1 + 0.8 * unit(hash(seed, cx, cz, 1))) * cellSize,
                (cz + 0.1 + 0.8 * unit(hash(seed, cx, cz, 2))) * cellSize};
    }

    static long pack(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    /** Smooth value noise in [-1, 1] on a 160-block lattice: bends the straight Voronoi edges into coastline-like ones. */
    double smooth(int x, int z, int salt) {
        final int lattice = 160;
        double fx = x / (double) lattice;
        double fz = z / (double) lattice;
        int ix = (int) Math.floor(fx);
        int iz = (int) Math.floor(fz);
        double tx = fade(fx - ix);
        double tz = fade(fz - iz);
        double a = unit(hash(seed, ix, iz, salt));
        double b = unit(hash(seed, ix + 1, iz, salt));
        double c = unit(hash(seed, ix, iz + 1, salt));
        double d = unit(hash(seed, ix + 1, iz + 1, salt));
        double v = (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * tz;
        return v * 2 - 1;
    }

    private static double fade(double t) {
        return t * t * (3 - 2 * t);
    }

    static long hash(long seed, int x, int z, int salt) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }
}
