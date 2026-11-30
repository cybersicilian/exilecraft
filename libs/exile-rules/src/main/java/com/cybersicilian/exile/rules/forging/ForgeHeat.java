package com.cybersicilian.exile.rules.forging;

/**
 * How hot a piece of metal is: it climbs towards its fire's temperature while held in it and falls towards the air's
 * once out, both by Newton's law of cooling. Nothing ticks: a piece stores the temperature it had at a game time and
 * {@link #cooled} works out what it is now, so a hot ingot in a chest cools like one in the hand.
 *
 * <p>The rates are tuned so that on a wood fire ({@link com.cybersicilian.exile.rules.HeatLevel#FIRE}, 1100 °C) steel
 * reaches its working heat in about 8 s and stays workable for about 10 s; on lava (1400 °C) it heats in about 4.5 s
 * and stays workable for about 25 s. Better heat buys working time, which is what the design asks of it.
 */
public final class ForgeHeat {
    public static final double AMBIENT = 20.0;
    /** Per tick, held in the fire. */
    public static final double HEAT_RATE = 0.0123;
    /** Per tick, in the air. Smithing's heat retention bonus slows it. */
    public static final double COOL_RATE = 0.00075;
    /** Below this a piece counts as cold and loses its heat data. */
    public static final double COLD = 60.0;

    private ForgeHeat() {
    }

    /** The temperature after {@code ticks} heading from {@code temp} towards {@code toward} at {@code rate}. */
    public static double approach(double temp, double toward, double rate, double ticks) {
        if (ticks <= 0) {
            return temp;
        }
        return toward + (temp - toward) * Math.exp(-rate * ticks);
    }

    /** A piece after {@code ticks} held in a fire of {@code fire} °C. Fire never cools a piece hotter than itself. */
    public static double heated(double temp, double fire, double ticks) {
        return temp >= fire ? temp : approach(temp, fire, HEAT_RATE, ticks);
    }

    /** A piece after {@code ticks} in the air, with {@code retention} (0 to below 1) of the cooling held back. */
    public static double cooled(double temp, double ticks, double retention) {
        double rate = COOL_RATE * (1.0 - Math.max(0.0, Math.min(0.9, retention)));
        return approach(temp, AMBIENT, rate, ticks);
    }

    /** Ticks a piece at {@code from} needs in a fire of {@code fire} °C to reach {@code to}; -1 if it never will. */
    public static double ticksToHeat(double from, double fire, double to) {
        if (from >= to) {
            return 0;
        }
        if (fire <= to) {
            return -1;
        }
        return Math.log((fire - from) / (fire - to)) / HEAT_RATE;
    }
}
