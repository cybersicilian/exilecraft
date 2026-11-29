package rearth.oritech.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Display-only conversion from internal FE to the modpack's unit system (joules and watts).
 * Stored values, configs and maths stay in FE; only text shown to players goes through here.
 * 1 FE = 100 J, and 1 FE/tick = 100 J * 20 ticks/s = 2000 W.
 */
public final class EnergyUnits {

    public static final long JOULES_PER_FE = 100;
    public static final long WATTS_PER_FE_PER_TICK = 2000;

    private static final String[] PREFIXES = {"", "k", "M", "G", "T", "P", "E"};

    private EnergyUnits() {
    }

    /** An energy amount given in FE, formatted as joules (e.g. "12.5 kJ"). */
    public static String joules(long fe) {
        return format((double) fe * JOULES_PER_FE, "J");
    }

    public static String joules(double fe) {
        return format(fe * JOULES_PER_FE, "J");
    }

    /** A rate given in FE/tick, formatted as watts (e.g. "20 kW"). */
    public static String watts(long fePerTick) {
        return format((double) fePerTick * WATTS_PER_FE_PER_TICK, "W");
    }

    public static String watts(double fePerTick) {
        return format(fePerTick * WATTS_PER_FE_PER_TICK, "W");
    }

    /** Three significant figures and an SI prefix, as the pack's style guide asks (e.g. "512 J", "1.23 kJ"). */
    private static String format(double value, String unit) {
        if (!Double.isFinite(value)) return "? " + unit;
        var index = 0;
        var rounded = round(value);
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
