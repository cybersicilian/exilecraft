package com.cybersicilian.exile_command.role.growth;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A sky bridge between two of a sky settlement's isles (#3589, docs/sky-cities.md § Bridges): a plank deck three wide
 * with a rail each side, hung from one isle's rim to the other's. It hangs as a rope bridge does (Ian, 2026-12-18:
 * "bridges should be roughly parabolic and curvey and windy"): the deck sags {@code sag} blocks at mid-span, a
 * parabola under the straight climb between the two tops, and it winds over the sky, {@code bow} blocks to one side
 * at mid-span and {@code wind} blocks one way then the other at the quarters. The deck climbs in half-block steps.
 * Pure, so generation, its test and the preview read the same cells. Its ends run {@link #INSIDE} blocks into each
 * isle, a plank threshold level with the isle's top, straight and level.
 *
 * @param y0 the first isle's top block (the deck's level there), {@code y1} the second's
 */
public record SkyBridge(int x0, int y0, int z0, int x1, int y1, int z1, int bow, int wind, int sag) {
    /** How far each end runs into its isle, and half the deck's and the whole bridge's width. */
    static final int INSIDE = 2, DECK = 1, RAIL = 2;
    /** The deepest a bridge sags, the span it takes to sag one block, and the steepest the deck runs (blocks a block). */
    static final int SAG = 5;
    static final double SAG_SPAN = 6, STEEP = 0.5;

    /** A straight, taut bridge. */
    public SkyBridge(int x0, int y0, int z0, int x1, int y1, int z1) {
        this(x0, y0, z0, x1, y1, z1, 0, 0, 0);
    }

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

    /** The straight bridge from the rim of {@code a} to the rim of {@code b}. */
    static SkyBridge between(SkyIsle a, SkyIsle b) {
        return between(a, b, 0, 0);
    }

    /**
     * The bridge from the rim of {@code a} to the rim of {@code b}, its ends on the line between their middles, bowed
     * and winding by these blocks, and sagging as deep as its span and its climb allow.
     */
    static SkyBridge between(SkyIsle a, SkyIsle b, int bow, int wind) {
        double dx = b.cx() - a.cx(), dz = b.cz() - a.cz(), len = Math.max(1, Math.hypot(dx, dz));
        double ux = dx / len, uz = dz / len;
        double ra = 0, rb = 0;
        while (ra < len && a.on((int) Math.round(a.cx() + ux * (ra + 0.5)), (int) Math.round(a.cz() + uz * (ra + 0.5)))) ra += 0.5;
        while (rb < len && b.on((int) Math.round(b.cx() - ux * (rb + 0.5)), (int) Math.round(b.cz() - uz * (rb + 0.5)))) rb += 0.5;
        ra = Math.max(0, ra - INSIDE);
        rb = Math.max(0, rb - INSIDE);
        SkyBridge taut = new SkyBridge((int) Math.round(a.cx() + ux * ra), a.floor() - 1, (int) Math.round(a.cz() + uz * ra),
                (int) Math.round(b.cx() - ux * rb), b.floor() - 1, (int) Math.round(b.cz() - uz * rb));
        return taut.hung(bow, wind);
    }

    /** This bridge bowed and winding by these blocks, with the sag its span and its climb allow. */
    SkyBridge hung(int bow, int wind) {
        double span = span();
        int climb = Math.abs(y1 - y0);
        int sag = (int) Math.max(0, Math.min(Math.min(SAG, Math.floor(span / SAG_SPAN)), Math.floor((STEEP * span - climb) / 4)));
        return new SkyBridge(x0, y0, z0, x1, y1, z1, bow, wind, sag);
    }

    /** How long it runs, end to end, as the crow flies. */
    double length() {
        return Math.hypot(x1 - x0, z1 - z0);
    }

    /** The hung part: between the two thresholds. */
    double span() {
        return Math.max(1, length() - 2 * INSIDE);
    }

    /** The lowest block of its deck. */
    int lowest() {
        return Math.min(y0, y1) - sag;
    }

    /** Where the deck's middle is {@code s} blocks along the chord: {x, z, height in blocks over y 0}. */
    double[] at(double s) {
        double len = Math.max(1, length()), ux = (x1 - x0) / len, uz = (z1 - z0) / len;
        double g = Math.min(1, Math.max(0, (s - INSIDE) / span()));
        double off = bow * Math.sin(Math.PI * g) + wind * Math.sin(2 * Math.PI * g);
        return new double[] {x0 + ux * s - uz * off, z0 + uz * s + ux * off, y0 + 1 + (y1 - y0) * g - sag * 4 * g * (1 - g)};
    }

    /**
     * Every column of the bridge, keyed by {x, z} packed ({@link #key}): the deck's columns, and the rails' where no
     * deck is. The deck is level and straight for {@link #INSIDE} at each end.
     */
    Map<Long, Cell> cells() {
        Map<Long, Cell> out = new LinkedHashMap<>();
        double len = length();
        if (len < 1) return out;
        for (int pass = 0; pass < 2; pass++) {   // the deck first, then rails where no deck came
            boolean rails = pass == 1;
            for (double s = 0; s <= len; s += 0.25) {
                double[] p = at(s), before = at(Math.max(0, s - 0.5)), after = at(Math.min(len, s + 0.5));
                double tx = after[0] - before[0], tz = after[1] - before[1], t = Math.max(0.01, Math.hypot(tx, tz));
                tx /= t;
                tz /= t;
                int half = (int) Math.round(2 * p[2]);
                for (double o = -RAIL; o <= RAIL; o += 0.5) {
                    boolean rail = Math.abs(o) > DECK + 0.5;
                    if (rail != rails || rail && (s < INSIDE + 0.5 || s > len - INSIDE - 0.5)) continue;
                    long key = key((int) Math.round(p[0] - tz * o), (int) Math.round(p[1] + tx * o));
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
