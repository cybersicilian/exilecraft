package com.cybersicilian.exile.rules;

/** Terraria-style money in four sizes, each 100 of the one below: 100 garnets = 1 topaz, 100 topaz = 1 sapphire,
 * 100 sapphires = 1 diamond. The pieces are gems sealed in glass beads (Ian, 2026-12-01: "four currency tiers, each
 * represented by gems rather than metal coins"); they were the copper, silver and gold coins and the diamond chip, and
 * amounts are still counted in the smallest piece under the old name, copper. No piece belongs to an act
 * (Ian, 2026-12-01); a payment's pieces fall out of its amount. */
public final class Coins {
    public record Purse(long diamond, int sapphire, int topaz, int garnet) {
        public long totalCopper() {
            return ((diamond * 100 + sapphire) * 100 + topaz) * 100 + garnet;
        }
    }

    private Coins() {}

    public static Purse split(long copper) {
        if (copper < 0) throw new IllegalArgumentException("negative money");
        int c = (int) (copper % 100);
        long rest = copper / 100;
        int s = (int) (rest % 100);
        rest /= 100;
        int g = (int) (rest % 100);
        return new Purse(rest / 100, g, s, c);
    }
}
