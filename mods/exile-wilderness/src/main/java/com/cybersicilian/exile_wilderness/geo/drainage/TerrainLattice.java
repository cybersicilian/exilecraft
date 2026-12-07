package com.cybersicilian.exile_wilderness.geo.drainage;

import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ground read on a lattice of nodes {@link #STEP} blocks apart, for fitting streams to the land between the plan's
 * coarse cells ({@link Reach}). Nodes are read a tile at a time on first use, each from its neighbour's answer (so a
 * reader can search a few blocks rather than the whole column), and kept in a bounded cache shared by every thread.
 * Pure: no Minecraft types.
 */
public final class TerrainLattice {
    /** Blocks between lattice nodes. */
    public static final int STEP = 8;
    /** Nodes per side of a cached tile. */
    private static final int TILE = 8;
    /** Tiles kept before the cache is thinned: 64 x 64 blocks each, about 300 bytes. */
    private static final int MAX_TILES = 16_384;

    private final Ground ground;
    private final ConcurrentHashMap<Long, int[]> tiles = new ConcurrentHashMap<>();

    public TerrainLattice(Ground ground) {
        this.ground = ground;
    }

    /** The ground at lattice node (i, j), the column (i * STEP, j * STEP). */
    public int node(int i, int j) {
        int ti = Math.floorDiv(i, TILE);
        int tj = Math.floorDiv(j, TILE);
        return tile(ti, tj)[(j - tj * TILE) * TILE + (i - ti * TILE)];
    }

    /** The ground at any point, bilinear between the four nodes around it. */
    public double height(double x, double z) {
        double fx = x / STEP;
        double fz = z / STEP;
        int i = (int) Math.floor(fx);
        int j = (int) Math.floor(fz);
        double u = fx - i;
        double v = fz - j;
        return (node(i, j) * (1 - u) + node(i + 1, j) * u) * (1 - v)
                + (node(i, j + 1) * (1 - u) + node(i + 1, j + 1) * u) * v;
    }

    /**
     * The ground at the column holding a point, read from the land itself rather than the lattice (dearer, but true to
     * a cliff the lattice blurs into a ramp), searched from the lattice's answer.
     */
    public int exact(double x, double z) {
        return ground.at((int) Math.floor(x), (int) Math.floor(z), (int) Math.round(height(x, z)));
    }

    private int[] tile(int ti, int tj) {
        long key = ((long) ti << 32) ^ (tj & 0xffffffffL);
        int[] t = tiles.get(key);
        if (t != null) {
            return t;
        }
        t = read(ti, tj); // outside the map's lock: a tile reads the same whichever thread reads it
        if (tiles.size() >= MAX_TILES) {
            thin();
        }
        int[] had = tiles.putIfAbsent(key, t);
        return had != null ? had : t;
    }

    /** Reads a tile's nodes in a snake, so each starts from the answer beside it. */
    private int[] read(int ti, int tj) {
        int[] t = new int[TILE * TILE];
        int guess = Ground.NO_GUESS;
        for (int b = 0; b < TILE; b++) {
            for (int s = 0; s < TILE; s++) {
                int a = (b & 1) == 0 ? s : TILE - 1 - s;
                guess = ground.at((ti * TILE + a) * STEP, (tj * TILE + b) * STEP, guess);
                t[b * TILE + a] = guess;
            }
        }
        return t;
    }

    /** Drops every other tile; the next fit that needs one reads it again. */
    private void thin() {
        boolean drop = false;
        for (Iterator<Long> it = tiles.keySet().iterator(); it.hasNext(); ) {
            it.next();
            if (drop) {
                it.remove();
            }
            drop = !drop;
        }
    }
}
