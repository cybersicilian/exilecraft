package com.cybersicilian.exile.rules.units;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Display-only conversion from FE to the pack's units, joules and watts (#35). Stored values, configs and maths stay
 * in FE; only text a player sees goes through here. 1 FE = 100 J, and 1 FE/tick = 100 J x 20 ticks/s = 2000 W.
 * The Oritech fork carries the same rules in {@code rearth.oritech.util.EnergyUnits}; keep the two in step.
 */
public final class EnergyUnits {
    public static final long JOULES_PER_FE = 100;
    public static final long WATTS_PER_FE_PER_TICK = 2000;

    private static final String[] PREFIXES = {"", "k", "M", "G", "T", "P", "E"};

    private EnergyUnits() {}

    /** An amount in FE, as joules ("12.5 kJ"). */
    public static String joules(double fe) {
        return format(fe * JOULES_PER_FE, "J");
    }

    /** A rate in FE/tick, as watts ("20 kW"). */
    public static String watts(double fePerTick) {
        return format(fePerTick * WATTS_PER_FE_PER_TICK, "W");
    }

    /** Three significant figures and an SI prefix ("512 J", "1.23 kJ"). */
    static String format(double value, String unit) {
        if (!Double.isFinite(value)) return "? " + unit;
        int index = 0;
        double rounded = round(value);
        while (Math.abs(rounded) >= 1000 && index < PREFIXES.length - 1) {
            value /= 1000;
            rounded = round(value);
            index++;
        }
        return BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString() + " " + PREFIXES[index] + unit;
    }

    private static double round(double value) {
        if (value == 0 || !Double.isFinite(value)) return value;
        return new BigDecimal(value).round(new MathContext(3, RoundingMode.HALF_UP)).doubleValue();
    }
}
