package com.cybersicilian.exile.rules.forging;

import java.util.Locale;
import java.util.Optional;

/**
 * The five quality grades of a forged part, Rough to Masterwork (design doc, "Heat and shape"). The grade comes from
 * how efficiently the piece was made: the fewest blows that could have done it over the blows struck ({@link DrawGrid}
 * caps it further by the marks left on the piece).
 * Smithing's {@code smithing.quality} bonus adds whole grades, the anvil caps it (a stone anvil tops out low), and a
 * Masterwork needs a perfect piece plus Smithing 99's chance.
 */
public enum ForgeQuality {
    ROUGH,
    PLAIN,
    FINE,
    SUPERIOR,
    MASTERWORK;

    /** Efficiency at or above which each grade from {@link #PLAIN} to {@link #SUPERIOR} is earned. */
    static final double PLAIN_AT = 0.45;
    static final double FINE_AT = 0.7;
    static final double SUPERIOR_AT = 0.9;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean atLeast(ForgeQuality other) {
        return compareTo(other) >= 0;
    }

    public static ForgeQuality min(ForgeQuality a, ForgeQuality b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    public static Optional<ForgeQuality> byId(String id) {
        for (ForgeQuality q : values()) {
            if (q.id().equals(id)) {
                return Optional.of(q);
            }
        }
        return Optional.empty();
    }

    /** The grade earned by efficiency alone. */
    public static ForgeQuality ofEfficiency(double efficiency) {
        if (efficiency >= SUPERIOR_AT) {
            return SUPERIOR;
        }
        if (efficiency >= FINE_AT) {
            return FINE;
        }
        return efficiency >= PLAIN_AT ? PLAIN : ROUGH;
    }

    /**
     * The grade of a finished piece.
     *
     * @param minMoves      the fewest strikes that could finish it ({@link DrawGrid.Work#minBlows})
     * @param strikes       the strikes it took, a cold strike on a metal that work-hardens counting twice
     * @param skillGrades   Smithing's {@code smithing.quality} bonus, in grades (whole grades count)
     * @param cap           the anvil's cap
     * @param masterwork    whether Smithing 99's masterwork chance came up for this piece
     */
    public static ForgeQuality grade(int minMoves, int strikes, double skillGrades, ForgeQuality cap,
                                     boolean masterwork) {
        double efficiency = strikes <= 0 ? 0.0 : Math.min(1.0, (double) minMoves / strikes);
        int index = ofEfficiency(efficiency).ordinal() + (int) Math.floor(Math.max(0.0, skillGrades));
        ForgeQuality earned = values()[Math.min(index, SUPERIOR.ordinal())];
        if (masterwork && efficiency >= 1.0) {
            earned = MASTERWORK;
        }
        return min(earned, cap);
    }
}
