package com.cybersicilian.exile.compat.numismatics;

/**
 * Create: Numismatics' six denominations, revalued in the pack's copper (#507). Numismatics counts every amount in its
 * smallest coin, the spur; with these values a spur is one copper (a garnet bead), so its prices, balances and
 * depositors all read in garnets, and the six price rows of its screens are one garnet, ten garnets, one topaz, ten
 * topaz, one sapphire and ten sapphires (128 of each at most, so a price runs to 14 diamonds).
 *
 * <p>No Minecraft or Numismatics types here: {@code CoinMixin} reads it while Numismatics' {@code Coin} enum is still
 * initialising.
 */
public final class Denominations {
    /** Copper per coin, by Numismatics' {@code Coin} ordinal: spur, bevel, sprocket, cog, crown, sun. */
    private static final int[] COPPER = {1, 10, 100, 1_000, 10_000, 100_000};

    private Denominations() {}

    /** Copper per coin of the denomination with this ordinal. */
    public static int copper(int ordinal) {
        return COPPER[ordinal];
    }

    /** The pack bead a denomination is shown as: 0 garnet, 1 topaz, 2 sapphire (Core's {@code Purse.Kind} order). */
    public static int coinKind(int ordinal) {
        return ordinal / 2;
    }

    /** How many of that coin a denomination is: one for spur, sprocket and crown; ten for bevel, cog and sun. */
    public static int coinCount(int ordinal) {
        return ordinal % 2 == 0 ? 1 : 10;
    }
}
