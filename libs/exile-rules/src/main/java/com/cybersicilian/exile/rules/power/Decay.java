package com.cybersicilian.exile.rules.power;

/**
 * A decaying cell: a charge of whole units, each lost independently like a radioactive atom, so the charge falls
 * with a half-life. The game samples a block only on random ticks, so the rule turns the per-unit decay constant
 * into the chance that one unit goes at a random tick.
 *
 * <p>A block is picked for a random tick with chance {@code speed / 4096} per tick (vanilla: {@code randomTickSpeed}
 * picks per 16x16x16 section), so random ticks come {@code 4096 / speed} ticks apart on average. With {@code n} units
 * and decay constant {@code ln 2 / halfLife} per unit per tick, the expected loss over that gap is
 * {@code n * ln 2 * (4096 / speed) / halfLife}; that is the chance one unit goes (capped at 1). A full cell of 15
 * units is spent after about {@code 4.8} half-lives (the harmonic number of 15 over ln 2).
 *
 * <p>Pure: no Minecraft classes.
 */
public final class Decay {
    /** Blocks in one chunk section, the pool a random tick picks from. */
    public static final int SECTION_BLOCKS = 16 * 16 * 16;

    private Decay() {}

    /**
     * The chance that one unit decays at a random tick.
     *
     * @param units          units left (0 or less: never)
     * @param halfLifeTicks  half-life in game ticks (0 or less: never)
     * @param randomTickSpeed the {@code randomTickSpeed} game rule (0 or less: never)
     */
    public static double chancePerRandomTick(int units, double halfLifeTicks, int randomTickSpeed) {
        if (units <= 0 || halfLifeTicks <= 0 || randomTickSpeed <= 0) return 0;
        double gap = (double) SECTION_BLOCKS / randomTickSpeed;
        return Math.min(1, units * Math.log(2) * gap / halfLifeTicks);
    }

    /** Expected ticks until a cell of {@code units} is spent: {@code halfLife / ln 2 * (1 + 1/2 + ... + 1/units)}. */
    public static double expectedLifeTicks(int units, double halfLifeTicks) {
        double h = 0;
        for (int k = 1; k <= units; k++) h += 1.0 / k;
        return halfLifeTicks / Math.log(2) * h;
    }
}
