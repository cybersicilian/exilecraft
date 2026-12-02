package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import java.util.Arrays;

/**
 * Cells laid on the ball a map draws (docs/globe.md § Generated on the sphere, rule 3). Their centres come from a 3D
 * lattice of {@code cellSize}, each jittered within the middle 80% of its lattice cube; those that fall within half a
 * cell of the sphere are kept and pulled onto it, about one per cellSize² of ball everywhere. A map column belongs to
 * the centre nearest its ball point by chord, after a warp of 3D value noise (renormalised onto the sphere) bends the
 * edges into coastline-like ones. So a cell is round on the ball, and long along the rim on the map, as the sphere's
 * map draws it. A column past the south pole is read over it (GlobeMap.overPole).
 *
 * <p>Pure arithmetic on the seed, worked out once: the centres, their map positions, and a grid of buckets holding the
 * centres by ball position, so a lookup costs the warp's 24 hashes and the centres in the 27 buckets round the point.
 * Keys are lattice ids, opaque to callers. mods/exile-wilderness/tools/ring_map.py mirrors this bit for bit (through
 * Seeded.hash3); tools/globe/js/rings.js follows the same rules with its own fast hash.
 */
public final class SphereCells {
    /** Blocks per lattice step of the warp's noise. */
    static final double WARP_SCALE = 160;

    private final long seed;
    private final double radius;
    private final int cellSize;
    private final int warp;
    /** Lattice indices run from -reach to reach on each axis. */
    private final int reach;
    private final int span;
    /** Lattice id -> cell number, or -1 where the jittered centre misses the surface. */
    private final int[] number;
    private final long[] keys;
    /** Per cell number: its centre on the ball (three values) and on the map (two). */
    private final double[] ball;
    private final double[] map;
    /** Bucket (laid out as lattice ids) -> its run of cell numbers in {@link #members}. */
    private final int[] first;
    private final int[] members;

    /** radius: the sphere's, in blocks; warp: how far (blocks on the ball) the noise bends cell edges. */
    public SphereCells(long seed, double radius, int cellSize, int warp) {
        this.seed = seed;
        this.radius = radius;
        this.cellSize = cellSize;
        this.warp = warp;
        this.reach = (int) Math.ceil(radius / cellSize) + 2;
        this.span = 2 * reach + 1;
        int ids = span * span * span;
        number = new int[ids];
        Arrays.fill(number, -1);
        long[] k = new long[ids];
        double[] b = new double[ids * 3];
        int n = 0;
        for (int ix = -reach; ix <= reach; ix++) {
            for (int iy = -reach; iy <= reach; iy++) {
                for (int iz = -reach; iz <= reach; iz++) {
                    double x = (ix + 0.1 + 0.8 * Seeded.unit(Seeded.hash3(seed, ix, iy, iz, 1))) * cellSize;
                    double y = (iy + 0.1 + 0.8 * Seeded.unit(Seeded.hash3(seed, ix, iy, iz, 2))) * cellSize;
                    double z = (iz + 0.1 + 0.8 * Seeded.unit(Seeded.hash3(seed, ix, iy, iz, 4))) * cellSize;
                    double m = Math.sqrt(x * x + y * y + z * z);
                    if (Math.abs(m - radius) > cellSize / 2.0) {
                        continue;
                    }
                    int id = id(ix, iy, iz);
                    number[id] = n;
                    k[n] = id;
                    b[3 * n] = x * radius / m;
                    b[3 * n + 1] = y * radius / m;
                    b[3 * n + 2] = z * radius / m;
                    n++;
                }
            }
        }
        keys = Arrays.copyOf(k, n);
        ball = Arrays.copyOf(b, 3 * n);
        map = new double[2 * n];
        int[] count = new int[ids + 1];
        for (int c = 0; c < n; c++) {
            double[] m = GlobeMap.fromSphere(ball[3 * c], ball[3 * c + 1], ball[3 * c + 2], radius);
            map[2 * c] = m[0];
            map[2 * c + 1] = m[1];
            count[bucketOf(c) + 1]++;
        }
        for (int i = 0; i < ids; i++) {
            count[i + 1] += count[i];
        }
        first = count.clone();
        members = new int[n];
        for (int c = 0; c < n; c++) {
            members[count[bucketOf(c)]++] = c;
        }
    }

    public double radius() {
        return radius;
    }

    public int cellSize() {
        return cellSize;
    }

    /** How many cells cover the ball. */
    public int count() {
        return keys.length;
    }

    /** The key of cell number n (0 to count() - 1, in lattice order). */
    public long key(int n) {
        return keys[n];
    }

    /** A key's cell number, or -1 for a key that is no cell. */
    public int numberOf(long key) {
        return key < 0 || key >= number.length ? -1 : number[(int) key];
    }

    /** The cell's centre on the map, in blocks: {x, z}. */
    public double[] centre(long key) {
        int n = known(key);
        return new double[] {map[2 * n], map[2 * n + 1]};
    }

    /** The cell's centre on the ball, in blocks: {x, y, z}, +y toward the map's centre. */
    public double[] point(long key) {
        int n = known(key);
        return new double[] {ball[3 * n], ball[3 * n + 1], ball[3 * n + 2]};
    }

    /** A seeded hash of the cell: its lattice point's (Seeded.hash3). */
    public long hash(long key, int salt) {
        int id = (int) key;
        return Seeded.hash3(seed, id / (span * span) - reach, id / span % span - reach, id % span - reach, salt);
    }

    /** The cell that owns the map column at (x, z). */
    public long cellAt(double x, double z) {
        return nearest(warped(x, z));
    }

    /** The ball point the column at (x, z) is judged from: its own (over the pole if past it), bent by the warp. */
    public double[] warped(double x, double z) {
        double[] at = GlobeMap.overPole(x, z, Math.PI * radius);
        double[] p = GlobeMap.toSphere(at[0], at[1], radius);
        double wx = p[0] + warp * bend(p, 11);
        double wy = p[1] + warp * bend(p, 12);
        double wz = p[2] + warp * bend(p, 13);
        double m = radius / Math.sqrt(wx * wx + wy * wy + wz * wz);
        return new double[] {wx * m, wy * m, wz * m};
    }

    private double bend(double[] p, int salt) {
        return 2 * Seeded.noise3(seed, p[0] / WARP_SCALE, p[1] / WARP_SCALE, p[2] / WARP_SCALE, salt) - 1;
    }

    /**
     * The cell whose centre is nearest a ball point by chord (ties to the lower key). It scans the buckets within one
     * of the point's own, and further out only while a centre beyond them could still be nearer.
     */
    public long nearest(double[] w) {
        int bx = bucket(w[0]);
        int by = bucket(w[1]);
        int bz = bucket(w[2]);
        long best = -1;
        double bestD = Double.POSITIVE_INFINITY;
        for (int r = 1; ; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        int x = bx + dx;
                        int y = by + dy;
                        int z = bz + dz;
                        if (r > 1 && Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) < r
                                || Math.abs(x) > reach || Math.abs(y) > reach || Math.abs(z) > reach) {
                            continue; // scanned at a smaller r, or off the lattice
                        }
                        int id = id(x, y, z);
                        for (int i = first[id]; i < first[id + 1]; i++) {
                            int c = members[i];
                            double ex = ball[3 * c] - w[0];
                            double ey = ball[3 * c + 1] - w[1];
                            double ez = ball[3 * c + 2] - w[2];
                            double d = ex * ex + ey * ey + ez * ez;
                            if (d < bestD || (d == bestD && keys[c] < best)) {
                                bestD = d;
                                best = keys[c];
                            }
                        }
                    }
                }
            }
            double clear = Math.min(inside(w[0], bx, r), Math.min(inside(w[1], by, r), inside(w[2], bz, r)));
            if (bestD <= clear * clear || r >= span) {
                return best;
            }
        }
    }

    /** How far v stands inside the run of buckets within r of bucket b: no centre outside it is nearer than this. */
    private double inside(double v, int b, int r) {
        return Math.min(v - (double) (b - r) * cellSize, (double) (b + r + 1) * cellSize - v);
    }

    private int bucket(double v) {
        return (int) Math.floor(v / cellSize);
    }

    private int bucketOf(int c) {
        return id(bucket(ball[3 * c]), bucket(ball[3 * c + 1]), bucket(ball[3 * c + 2]));
    }

    private int id(int ix, int iy, int iz) {
        return ((ix + reach) * span + (iy + reach)) * span + (iz + reach);
    }

    private int known(long key) {
        int n = numberOf(key);
        if (n < 0) {
            throw new IllegalArgumentException("no cell " + key);
        }
        return n;
    }
}
