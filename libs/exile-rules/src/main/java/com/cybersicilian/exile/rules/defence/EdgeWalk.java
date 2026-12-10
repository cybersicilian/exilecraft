package com.cybersicilian.exile.rules.defence;

/**
 * Reads one stretch of a town's edge the way a raider meets it (docs/invasions-and-defense.md, the weak points): a
 * walker starts on the ground at the muster ring and walks in along one bearing, a column at a time, as a mob would:
 * it walks on where its feet and head are clear (dropping down to the ground, or floating on water), steps up onto a
 * block no taller than one, and stops at the first thing it can't pass. That thing is the stretch's {@link Front}: how
 * high it stands above the walker's feet, whether every block of it is too tough for a breacher, whether its outer face
 * has a lip at the top (an overhang beside it, or a block whose own lip hangs out), how deep a footing a sapper meets
 * under it (and whether a listening drum hears digging there), the guns covering its top, and the traps the walker
 * crossed on its way in. A bearing that reaches the town's middle with nothing in the way reads as
 * open. No Minecraft types: the world answers through
 * {@link Bearing} (Legends' {@code WallSurvey}).
 */
public final class EdgeWalk {
    /** The furthest a walker drops looking for ground (a cliff edge, a ditch). */
    static final int DROP = 16;
    /** The tallest barrier read; past this a wall is simply tall. */
    static final int TALL = 12;

    private EdgeWalk() {
    }

    /**
     * The blocks along one bearing: column {@code r} is {@code r} blocks out from the town's centre, {@code y} the block
     * height. Columns further out are outside.
     */
    public interface Bearing {
        /** Whether column {@code r}'s chunk is there to read. */
        boolean loaded(int r);

        /** The height a walker stands at on column {@code r}: the first open block over its ground or water. */
        int ground(int r);

        /** Something a walker bumps into: not air, fluid or plants; logs and leaves are walked round (a tree is no wall). */
        boolean solid(int r, int y);

        /** How high the block's collision rises in its own space: 1 for a full block, 1.5 for a fence, 0.5 for a slab. */
        double rise(int r, int y);

        /** Water or lava, which a walker floats on. */
        boolean fluid(int r, int y);

        /** Too tough for a breacher to break. */
        boolean hard(int r, int y);

        /** Too tough for a sapper to dig through, or water or lava (a moat). */
        boolean deep(int r, int y);

        /** Turrets whose reach covers this spot. */
        int guns(int r, int y);

        /**
         * The block's own lip hangs out over its outer face, toward column {@code r + 1} (barbed coping, #1907): a lip
         * whatever stands beside it.
         */
        default boolean overhangs(int r, int y) {
            return false;
        }

        /** A listening drum hears digging at this spot (#1946): a sapper under it would be heard. */
        default boolean heard(int r, int y) {
            return false;
        }

        /** Traps a walker standing at this spot walks through: barbed wire, a mine (#1912). */
        default int traps(int r, int y) {
            return 0;
        }
    }

    /** One stretch as read, and the column its barrier stands in: -1 when nothing stops a walker on the bearing. */
    public record Reach(Front front, int at) {
    }

    /** Walks in from {@code outer} to {@code inner} (column distances) and reads the first barrier met. */
    public static Front walk(Bearing b, int outer, int inner) {
        return meet(b, outer, inner).front();
    }

    /** As {@link #walk}, with where the barrier stands, so a raider can be sent at it (#1906). */
    public static Reach meet(Bearing b, int outer, int inner) {
        if (outer <= inner) throw new IllegalArgumentException("the walk goes inward");
        if (!b.loaded(outer)) return new Reach(Front.OPEN, -1);
        int foot = b.ground(outer);
        int traps = b.traps(outer, foot); // the killing ground: traps on the walk in, up to the barrier (#1912)
        for (int r = outer - 1; r >= inner; r--) {
            if (!b.loaded(r)) return new Reach(Front.OPEN, -1);
            if (!b.solid(r, foot) && !b.solid(r, foot + 1)) {
                foot = land(b, r, foot);
            } else if (b.solid(r, foot) && b.rise(r, foot) <= 1 && !b.solid(r, foot + 1) && !b.solid(r, foot + 2)) {
                foot++; // a step up
            } else {
                return new Reach(barrier(b, r, foot, traps), r);
            }
            traps += b.traps(r, foot);
        }
        return new Reach(new Front(0, false, false, 0, b.guns(inner, foot), false, traps), -1);
    }

    /** Where a walker that came into column {@code r} at {@code foot} ends up: down on the ground, or on the water. */
    private static int land(Bearing b, int r, int foot) {
        int y = foot;
        while (y > foot - DROP && !b.solid(r, y - 1) && !b.fluid(r, y - 1)) y--;
        return y;
    }

    /** The barrier standing in column {@code r} before a walker at {@code foot} in column {@code r + 1}. */
    private static Front barrier(Bearing b, int r, int foot, int traps) {
        int y = foot;
        while (y < foot + TALL && !b.solid(r, y)) y++; // a gap at the feet, under a lintel at head height
        boolean hard = true;
        int top = y;
        while (y < foot + TALL && b.solid(r, y)) {
            hard &= b.hard(r, y);
            top = y++;
        }
        double wall = top - foot + b.rise(r, top);
        // An overhang on the outer face, level with the top and over the walker's head, with open air under it; or a
        // top block whose own lip hangs out (barbed coping).
        boolean lip = top >= foot + 2 && b.solid(r + 1, top) && !b.solid(r + 1, top - 1) || b.overhangs(r, top);
        int footing = 0;
        while (footing < Front.DEEP && b.deep(r, foot - 1 - footing)) footing++;
        // A drum that hears a dig just under the wall's foot hears any sapper working there (#1946).
        return new Front(wall, hard, lip, footing, b.guns(r, top), b.heard(r, foot - 1), traps);
    }
}
