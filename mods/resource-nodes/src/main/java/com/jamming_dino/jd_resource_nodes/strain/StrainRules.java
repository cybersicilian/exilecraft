package com.jamming_dino.jd_resource_nodes.strain;

/**
 * Every number the strain rule uses, in one record so they are data (the {@code strain} block of
 * {@code config/jd_resource_nodes.json}). Friendsgiving fork (FORK.md, change 1); Ian, 2026-11-30.
 *
 * @param impureReserve harvests an impure node gives before it is spent
 * @param normalReserve harvests a normal node gives before it is spent
 * @param pureReserve   harvests a pure node gives before it is spent
 * @param impureYield   items per harvest from an impure node (upstream's drop count)
 * @param normalYield   items per harvest from a normal node
 * @param pureYield     items per harvest from a pure node
 * @param stretch       how far strain stretches the refill: {@code base x (1 + strain / reserve x stretch)}
 * @param ratedDrawFe   FE per tick a node pressurizer draws for one node at full relief
 */
public record StrainRules(
        int impureReserve,
        int normalReserve,
        int pureReserve,
        int impureYield,
        int normalYield,
        int pureYield,
        double stretch,
        int ratedDrawFe
) {
    /** Ian's numbers (docs/progression/families/factory-sim.md); the rated draw is a first draft (rule 10). */
    public static final StrainRules DEFAULT = new StrainRules(64, 160, 400, 1, 2, 4, 3.0, 128);

    public StrainRules {
        if (impureReserve < 1 || normalReserve < 1 || pureReserve < 1) {
            throw new IllegalArgumentException("Every reserve must be at least one harvest");
        }
        if (impureYield < 0 || normalYield < 0 || pureYield < 0) {
            throw new IllegalArgumentException("A yield cannot be negative");
        }
        if (!(stretch >= 0) || Double.isInfinite(stretch)) {
            throw new IllegalArgumentException("Stretch must be a finite number of at least 0");
        }
        if (ratedDrawFe < 1) {
            throw new IllegalArgumentException("The rated draw must be at least 1 FE per tick");
        }
    }

    public int reserve(Purity purity) {
        return switch (purity) {
            case IMPURE -> impureReserve;
            case NORMAL -> normalReserve;
            case PURE -> pureReserve;
        };
    }

    public int yield(Purity purity) {
        return switch (purity) {
            case IMPURE -> impureYield;
            case NORMAL -> normalYield;
            case PURE -> pureYield;
        };
    }
}
