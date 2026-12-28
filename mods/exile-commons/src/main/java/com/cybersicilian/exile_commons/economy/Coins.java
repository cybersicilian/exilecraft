package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_core.purse.BeadText;

/**
 * The pack's trade money: four gems sealed in glass beads (Ian, 2026-12-01), garnet, topaz, sapphire and diamond, 100
 * of each worth one of the next. They replaced the copper, silver and gold coins and the diamond chip at the same
 * worths, and the code keeps the old words: money is "coins", and every amount is a count of the smallest bead, a
 * garnet, still named {@code copper} in fields, data and the loot entry's value. The arithmetic is Exile Core's
 * ({@link com.cybersicilian.exile.rules.Coins}, one system per job); this adds the kinds, the item-facing split and the
 * short text Commons shows. No kind belongs to an act (Ian, 2026-12-01): what a payment pays in falls out of its amount.
 */
public final class Coins {
    public static final long GARNET = 1L;
    public static final long TOPAZ = 100L;
    public static final long SAPPHIRE = 100L * TOPAZ;
    public static final long DIAMOND = 100L * SAPPHIRE;

    /** Bead kinds from smallest to largest. */
    public enum Kind {
        GARNET(Coins.GARNET), TOPAZ(Coins.TOPAZ), SAPPHIRE(Coins.SAPPHIRE), DIAMOND(Coins.DIAMOND);

        public final long value;

        Kind(long value) {
            this.value = value;
        }
    }

    private Coins() {
    }

    /** Splits an amount into the fewest beads: {garnet, topaz, sapphire, diamond}. */
    public static long[] split(long copper) {
        com.cybersicilian.exile.rules.Coins.Purse p = com.cybersicilian.exile.rules.Coins.split(copper);
        return new long[] {p.garnet(), p.topaz(), p.sapphire(), p.diamond()};
    }

    /** Total value of a bead count {garnet, topaz, sapphire, diamond}. */
    public static long total(long[] counts) {
        long sum = 0;
        for (int i = 0; i < 4; i++) {
            sum = Math.addExact(sum, Math.multiplyExact(counts[i], Kind.values()[i].value));
        }
        return sum;
    }

    /** Each count followed by its bead icon, largest first. */
    public static String format(long copper) {
        return BeadText.format(copper);
    }
}
