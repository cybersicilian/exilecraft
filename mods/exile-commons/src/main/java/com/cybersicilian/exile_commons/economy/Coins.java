package com.cybersicilian.exile_commons.economy;

/**
 * The pack's trade money: copper, silver and gold coins and diamond chips, 100 of each worth one of the next.
 * All amounts in code are a count of copper. The arithmetic is Exile Core's ({@link com.cybersicilian.exile.rules.Coins},
 * one system per job); this adds the coin kinds, the item-facing split and the short text Commons shows.
 */
public final class Coins {
    public static final long COPPER = 1L;
    public static final long SILVER = 100L;
    public static final long GOLD = 100L * SILVER;
    public static final long DIAMOND = 100L * GOLD;

    /** Coin kinds from smallest to largest. */
    public enum Kind {
        COPPER(Coins.COPPER, "c"), SILVER(Coins.SILVER, "s"), GOLD(Coins.GOLD, "g"), DIAMOND(Coins.DIAMOND, "d");

        public final long value;
        public final String suffix;

        Kind(long value, String suffix) {
            this.value = value;
            this.suffix = suffix;
        }
    }

    private Coins() {
    }

    /** Splits an amount into the fewest coins: {copper, silver, gold, diamond}. */
    public static long[] split(long copper) {
        com.cybersicilian.exile.rules.Coins.Purse p = com.cybersicilian.exile.rules.Coins.split(copper);
        return new long[] {p.copper(), p.silver(), p.gold(), p.diamond()};
    }

    /** Total value of a coin count {copper, silver, gold, diamond}. */
    public static long total(long[] counts) {
        long sum = 0;
        for (int i = 0; i < 4; i++) {
            sum = Math.addExact(sum, Math.multiplyExact(counts[i], Kind.values()[i].value));
        }
        return sum;
    }

    /** Short text such as "1g 20s 5c"; "0c" for nothing. */
    public static String format(long copper) {
        long[] parts = split(copper);
        StringBuilder sb = new StringBuilder();
        for (int i = 3; i >= 0; i--) {
            if (parts[i] > 0) {
                if (!sb.isEmpty()) {
                    sb.append(' ');
                }
                sb.append(parts[i]).append(Kind.values()[i].suffix);
            }
        }
        return sb.isEmpty() ? "0c" : sb.toString();
    }

    /** The largest coin kind worth spending for an act, from the design bible's progression map. */
    public static Kind topCoinForAct(int act) {
        return Kind.valueOf(com.cybersicilian.exile.rules.Coins.topCoinForAct(act).toUpperCase(java.util.Locale.ROOT));
    }
}
