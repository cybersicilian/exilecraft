package com.cybersicilian.exile_command.role.growth;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A sky bridge between two of a sky settlement's isles (#3589, docs/sky-cities.md § Bridges): a plank deck three wide
 * with a rail each side, straight from one isle's rim to the other's, climbing in half-block steps where the isles
 * stand at different heights. Pure, so generation, its test and the preview read the same cells. Its ends run
 * {@link #INSIDE} blocks into each isle, a plank threshold level with the isle's top.
 *
 * @param y0 the first isle's top block (the deck's level there), {@code y1} the second's
 */
public record SkyBridge(int x0, int y0, int z0, int x1, int y1, int z1) {
    /** How far each end runs into its isle, and half the deck's and the whole bridge's width. */
    static final int INSIDE = 2, DECK = 1, RAIL = 2;

    /** One column of the bridge: its top in half-blocks over y 0 (a whole block's top is even), and whether it is rail. */
    public record Cell(int half, boolean rail) {
        /** The block the deck or the rail's footing fills. */
        public int y() {
            return Math.floorDiv(half - 1, 2);
        }

        /** Whether the deck here is the lower half of its block (a bottom slab). */
        public boolean slab() {
            return !rail && Math.floorMod(half, 2) == 1;
        }
    }

    /** The bridge from the rim of {@code a} to the rim of {@code b}, along the line between their middles. */
    static SkyBridge between(SkyIsle a, SkyIsle b) {
        double dx = b.cx() - a.cx(), dz = b.cz() - a.cz(), len = Math.max(1, Math.hypot(dx, dz));
        double ux = dx / len, uz = dz / len;
        double ra = 0, rb = 0;
        while (ra < len && a.on((int) Math.round(a.cx() + ux * (ra + 0.5)), (int) Math.round(a.cz() + uz * (ra + 0.5)))) ra += 0.5;
        while (rb < len && b.on((int) Math.round(b.cx() - ux * (rb + 0.5)), (int) Math.round(b.cz() - uz * (rb + 0.5)))) rb += 0.5;
        ra = Math.max(0, ra - INSIDE);
        rb = Math.max(0, rb - INSIDE);
        return new SkyBridge((int) Math.round(a.cx() + ux * ra), a.floor() - 1, (int) Math.round(a.cz() + uz * ra),
                (int) Math.round(b.cx() - ux * rb), b.floor() - 1, (int) Math.round(b.cz() - uz * rb));
    }

    /** How long it runs, end to end. */
    double length() {
        return Math.hypot(x1 - x0, z1 - z0);
    }

    /**
     * Every column of the bridge, keyed by {x, z} packed ({@link #key}): the deck's columns, and the rails' where no
     * deck is. The deck is level for {@link #INSIDE} at each end and climbs evenly between.
     */
    Map<Long, Cell> cells() {
        Map<Long, Cell> out = new LinkedHashMap<>();
        double len = length();
        if (len < 1) return out;
        double ux = (x1 - x0) / len, uz = (z1 - z0) / len, span = Math.max(1, len - 2 * INSIDE);
        for (int pass = 0; pass < 2; pass++) {   // the deck first, then rails where no deck came
            boolean rails = pass == 1;
            for (double s = 0; s <= len; s += 0.5) {
                double f = Math.min(1, Math.max(0, (s - INSIDE) / span));
                int half = 2 * (y0 + 1) + (int) Math.round(2 * (y1 - y0) * f);
                for (double o = -RAIL; o <= RAIL; o += 0.5) {
                    boolean rail = Math.abs(o) > DECK + 0.5;
                    if (rail != rails || rail && (s < INSIDE + 0.5 || s > len - INSIDE - 0.5)) continue;
                    long key = key((int) Math.round(x0 + ux * s - uz * o), (int) Math.round(z0 + uz * s + ux * o));
                    // a rail's footing is a whole block: the deck's level rounded up
                    out.putIfAbsent(key, new Cell(rail ? half + Math.floorMod(half, 2) : half, rail));
                }
            }
        }
        return out;
    }

    static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    static int x(long key) {
        return (int) (key >> 32);
    }

    static int z(long key) {
        return (int) key;
    }
}
