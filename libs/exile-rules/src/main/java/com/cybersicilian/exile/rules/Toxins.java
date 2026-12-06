package com.cybersicilian.exile.rules;

/**
 * The toxin load food carries out of smog (docs/food-late.md § Act 7, #2385; the body's side is #981). A crop harvested
 * where the chunk's air pressure is past the {@link Spec#taintLine} carries mercury and arsenic in proportion to that
 * pressure, unless it grew in a clean greenhouse (a room that passes the grow room's SEALED and FILTERED tests,
 * {@link GrowRoom#CLEAN_AIR}). A crop in a clean greenhouse also grows at full speed whatever the air ({@link #growth}).
 *
 * <p>Until pollution by compound lands (#977), the air is one number, so the load is the pressure split between the two
 * metals by {@link Spec}; then a chunk's mercury and arsenic shares replace the split. Amounts are whole units, so a
 * harvest has only a few possible loads and tainted stacks still merge ({@link Load#worse}).</p>
 */
public final class Toxins {
    private Toxins() {}

    /**
     * What a food (or, for #981, a body) carries, in whole units.
     *
     * @param mercury mercury units
     * @param arsenic arsenic units
     */
    public record Load(int mercury, int arsenic) {
        public static final Load NONE = new Load(0, 0);

        public Load {
            mercury = Math.max(0, mercury);
            arsenic = Math.max(0, arsenic);
        }

        public boolean clean() { return mercury == 0 && arsenic == 0; }

        public int total() { return mercury + arsenic; }

        /** Two loads together: what eating adds to a body (#981). */
        public Load plus(Load o) { return new Load(mercury + o.mercury, arsenic + o.arsenic); }

        /**
         * A dish made from tainted ingredients (#2456): their loads added up (one per ingredient item) and shared over
         * the {@code dishes} the recipe makes, rounded up, so cooking never washes metal out.
         */
        public static Load dish(java.util.List<Load> ingredients, int dishes) {
            int hg = 0, as = 0;
            for (Load l : ingredients) { hg += l.mercury; as += l.arsenic; }
            int n = Math.max(1, dishes);
            return new Load((hg + n - 1) / n, (as + n - 1) / n);
        }

        /** Two tainted stacks merged: the higher of each metal, so a merge never makes food safer. */
        public static Load worse(Load a, Load b) {
            return new Load(Math.max(a.mercury, b.mercury), Math.max(a.arsenic, b.arsenic));
        }
    }

    /**
     * @param taintLine     air pressure (0 to 1) past which a harvest is stamped; at or under it, none
     * @param mercuryAtFull mercury units a harvest carries at full pressure (1)
     * @param arsenicAtFull arsenic units a harvest carries at full pressure
     */
    public record Spec(double taintLine, int mercuryAtFull, int arsenicAtFull) {
        /** Drafts: taint line 0.25 (#2385), 6 mercury and 4 arsenic at full pressure. */
        public static final Spec DEFAULT = new Spec(0.25, 6, 4);

        public Spec {
            taintLine = Math.max(0, Math.min(1, taintLine));
            mercuryAtFull = Math.max(0, mercuryAtFull);
            arsenicAtFull = Math.max(0, arsenicAtFull);
        }
    }

    /** Is air at this pressure past the taint line? */
    public static boolean tainted(double pressure, Spec spec) { return pressure > spec.taintLine(); }

    /**
     * The load a harvest carries: none in a clean greenhouse or at or under the taint line; past it, each metal's
     * full amount times the pressure (at most 1), rounded up, so a stamped harvest always carries some of each.
     */
    public static Load harvest(double pressure, boolean grownClean, Spec spec) {
        if (grownClean || !tainted(pressure, spec)) return Load.NONE;
        double p = Math.min(1, pressure);
        return new Load((int) Math.ceil(spec.mercuryAtFull() * p), (int) Math.ceil(spec.arsenicAtFull() * p));
    }

    /** The share of normal growth a crop gets: the air's ({@code airGrowth}), or all of it in a clean greenhouse. */
    public static double growth(double airGrowth, boolean grownClean) {
        return grownClean ? 1.0 : Math.max(0, Math.min(1, airGrowth));
    }
}
