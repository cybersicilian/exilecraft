package io.github.stainlessstasis.manifold.rules;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * The pack's power units (#35, docs/progression/families/create-power.md): the grid speaks watts, energy is joules,
 * and FE appears only at the edges at 1 FE = 100 J, so 1 FE/t = 2,000 W. Satisfactory's numbers are scaled onto the
 * pack's: 1 Satisfactory MW is 10 kW (a constructor's 4 MW is 40 kW, beside Crafts &amp; Additions' 144 kW alternator).
 */
public final class PowerUnits {
    public static final int TICKS_PER_SECOND = 20;
    public static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;
    public static final double JOULES_PER_FE = 100;
    public static final double WATTS_PER_FE_PER_TICK = JOULES_PER_FE * TICKS_PER_SECOND;
    public static final double WATTS_PER_SATISFACTORY_MW = 10_000;

    private static final String[] PREFIXES = {"", "k", "M", "G", "T", "P"};
    private static final MathContext THREE_FIGURES = new MathContext(3, RoundingMode.HALF_UP);

    private PowerUnits() {}

    public static double wattsFromFePerTick(double fePerTick) {
        return fePerTick * WATTS_PER_FE_PER_TICK;
    }

    public static double fePerTickFromWatts(double watts) {
        return watts / WATTS_PER_FE_PER_TICK;
    }

    /** The FE that {@code watts} delivers over {@code ticks}. */
    public static double feOver(double watts, double ticks) {
        return fePerTickFromWatts(watts) * ticks;
    }

    /** A Satisfactory rating in MW, as the pack's watts. */
    public static double fromSatisfactoryMw(double megawatts) {
        return megawatts * WATTS_PER_SATISFACTORY_MW;
    }

    /** Watts with an SI prefix and three significant figures: {@code 40.0 kW}, {@code 144 kW}, {@code 2.00 MW}. */
    public static String watts(double watts) {
        return si(watts, "W");
    }

    /** Joules in the same style: {@code 2.00 MJ}. */
    public static String joules(double joules) {
        return si(joules, "J");
    }

    static String si(double value, String unit) {
        if (!Double.isFinite(value)) return "? " + unit;
        if (value == 0) return "0 " + unit;
        double rounded = new BigDecimal(value).round(THREE_FIGURES).doubleValue();
        int index = (int) Math.floor(Math.log10(Math.abs(rounded)) / 3);
        index = Math.max(0, Math.min(PREFIXES.length - 1, index));
        double scaled = rounded / Math.pow(1000, index);
        int decimals = Math.max(0, 2 - (int) Math.floor(Math.log10(Math.abs(scaled))));
        return String.format(Locale.ROOT, "%." + decimals + "f %s%s", scaled, PREFIXES[index], unit);
    }
}
