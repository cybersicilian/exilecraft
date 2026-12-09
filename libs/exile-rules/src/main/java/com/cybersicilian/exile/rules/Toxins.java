package com.cybersicilian.exile.rules;

/**
 * The toxin load food carries out of smog (docs/food-late.md § Act 7, #2385; the body's side is #981). A crop harvested
 * where the chunk's air pressure is past the {@link Spec#taintLine} carries mercury and arsenic in proportion to that
 * pressure, unless it grew in a clean greenhouse (a room that passes the grow room's SEALED and FILTERED tests,
 * {@link GrowRoom#CLEAN_AIR}). A crop in a clean greenhouse also grows at full speed whatever the air ({@link #growth}).
 *
 * <p>Each metal follows the chunk's own air (#977, #2469): its load is its full amount times the pressure, times its
 * share of the air over {@link Spec#metalShareAtFull} (at most 1), so a chunk polluted only by a mercury source
 * stamps mercury and no arsenic, and wood smoke stamps nothing. A chunk with no compound record (air from before
 * #977) splits the pressure by {@link Spec} alone. Amounts are whole units, so a harvest has only a few possible
 * loads and tainted stacks still merge ({@link Load#worse}).</p>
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

        /**
         * A batch whose ingredients carried {@code batch} in all joins a stack of {@code kept} items at {@code each}
         * (#2811, a cooking pot's or stove's output slot): the stack's whole load is shared over its
         * {@code kept + made} items, rounded up, so hot and clean meals of a kind share a slot without the pot
         * stalling. Never safer than the true average, never worse than {@link #worse}.
         */
        public static Load pooled(Load each, int kept, Load batch, int made) {
            int n = Math.max(1, Math.max(0, kept) + Math.max(0, made));
            int k = Math.max(0, kept);
            return dish(java.util.List.of(new Load(each.mercury * k, each.arsenic * k), batch), n);
        }
    }

    /**
     * @param taintLine     air pressure (0 to 1) past which a harvest is stamped; at or under it, none
     * @param mercuryAtFull mercury units a harvest carries at full pressure (1)
     * @param arsenicAtFull arsenic units a harvest carries at full pressure
     * @param metalShareAtFull a metal's share of the air (0 to 1) at which it carries its full amount (#2469)
     */
    public record Spec(double taintLine, int mercuryAtFull, int arsenicAtFull, double metalShareAtFull) {
        /** The draft share: one part in twenty of the air, about what coal smoke carries of the two together. */
        public static final double METAL_SHARE_AT_FULL = 0.05;
        /** Drafts: taint line 0.25 (#2385), 6 mercury and 4 arsenic at full pressure, full at a 5% share. */
        public static final Spec DEFAULT = new Spec(0.25, 6, 4, METAL_SHARE_AT_FULL);

        public Spec {
            taintLine = Math.max(0, Math.min(1, taintLine));
            mercuryAtFull = Math.max(0, mercuryAtFull);
            arsenicAtFull = Math.max(0, arsenicAtFull);
            metalShareAtFull = metalShareAtFull > 0 ? Math.min(1, metalShareAtFull) : METAL_SHARE_AT_FULL;
        }

        public Spec(double taintLine, int mercuryAtFull, int arsenicAtFull) {
            this(taintLine, mercuryAtFull, arsenicAtFull, METAL_SHARE_AT_FULL);
        }
    }

    /** Is air at this pressure past the taint line? */
    public static boolean tainted(double pressure, Spec spec) { return pressure > spec.taintLine(); }

    /**
     * The load a harvest carries where the air's makeup is unknown (no compound record, air from before #977): none in
     * a clean greenhouse or at or under the taint line; past it, each metal's full amount times the pressure (at most
     * 1), rounded up, so a stamped harvest always carries some of each.
     */
    public static Load harvest(double pressure, boolean grownClean, Spec spec) {
        if (grownClean || !tainted(pressure, spec)) return Load.NONE;
        double p = Math.min(1, pressure);
        return new Load((int) Math.ceil(spec.mercuryAtFull() * p), (int) Math.ceil(spec.arsenicAtFull() * p));
    }

    /**
     * The load a harvest carries from air of known makeup (#2469): none in a clean greenhouse or at or under the taint
     * line; past it, each metal's full amount times the pressure (at most 1) times its share of the air over
     * {@link Spec#metalShareAtFull} (at most 1), rounded up. A metal absent from the air is never stamped.
     *
     * @param mercuryShare mercury's share of the chunk's air, 0 to 1
     * @param arsenicShare arsenic's share of the chunk's air, 0 to 1
     */
    public static Load harvest(double pressure, boolean grownClean, Spec spec, double mercuryShare, double arsenicShare) {
        if (grownClean || !tainted(pressure, spec)) return Load.NONE;
        double p = Math.min(1, pressure);
        return new Load(metal(spec.mercuryAtFull(), p, mercuryShare, spec), metal(spec.arsenicAtFull(), p, arsenicShare, spec));
    }

    private static int metal(int atFull, double pressure, double share, Spec spec) {
        if (share <= 0) return 0;
        return (int) Math.ceil(atFull * pressure * Math.min(1, share / spec.metalShareAtFull()));
    }

    /** The share of normal growth a crop gets: the air's ({@code airGrowth}), or all of it in a clean greenhouse. */
    public static double growth(double airGrowth, boolean grownClean) {
        return grownClean ? 1.0 : Math.max(0, Math.min(1, airGrowth));
    }
}
