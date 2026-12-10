package com.hbm.ntm.fuel;

import java.util.Optional;

/**
 * How far uranium is enriched in U-235 (plan § 2, keep row 3). Each pass through a centrifuge raises UF6 one grade,
 * and the cascade is centrifuges piped in a row; what is spun off is depleted. Natural uranium is the pack's one
 * uranium item (ChemLib's, rule 7), so only the grades above and below it are this mod's items.
 */
public enum UraniumGrade {
    /** Tails: U-235 below natural. Dense and weakly radioactive. */
    DEPLETED(0.3),
    /** As mined, 0.7% U-235. */
    NATURAL(0.7),
    /** Low-enriched, about 4%: Oritech's reactor fuel. */
    REACTOR(4.0),
    /** Highly enriched, 90% and up: the gun-type core (slice 5). */
    WEAPONS(90.0);

    /** Percent U-235, for tooltips and the GameTest's ordering check. */
    public final double u235;

    UraniumGrade(double u235) { this.u235 = u235; }

    /** The grade one centrifuge pass reaches from this one; empty for weapons grade (the top) and depleted tails. */
    public Optional<UraniumGrade> next() {
        return switch (this) {
            case NATURAL -> Optional.of(REACTOR);
            case REACTOR -> Optional.of(WEAPONS);
            default -> Optional.empty();
        };
    }

    /** Passes from this grade to {@code target} through {@link #next()}, or -1 when the cascade never reaches it. */
    public int passesTo(UraniumGrade target) {
        UraniumGrade g = this;
        for (int n = 0; n <= values().length; n++) {
            if (g == target) return n;
            Optional<UraniumGrade> up = g.next();
            if (up.isEmpty()) return -1;
            g = up.get();
        }
        return -1;
    }
}
