package com.cybersicilian.exile.rules.units;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Display-only conversion from FE to the pack's units, joules and watts (#35). Stored values, configs and maths stay
 * in FE; only text a player sees goes through here. 1 FE = 100 J, and 1 FE/tick = 100 J x 20 ticks/s = 2000 W.
 * The Oritech fork carries the same rules in {@code rearth.oritech.util.EnergyUnits}; keep the two in step.
 *
 * <p>Fire and rotation use the same scale: one furnace burn tick is 2.5 kJ, so a burner draws 2.5 kJ x 20 = 50 kW and
 * coal's 1600 burn ticks are 4 MJ; one Create stress unit (su) is 10 W; one food Calorie (kcal) is 4.184 kJ.
 */
public final class EnergyUnits {
    public static final long JOULES_PER_FE = 100;
    public static final long WATTS_PER_FE_PER_TICK = JOULES_PER_FE * PhysicalUnits.TICKS_PER_SECOND;
    public static final long JOULES_PER_BURN_TICK = 2500;
    /** What a burner (a furnace, a fire) draws while it burns: one burn tick per game tick. */
    public static final long BURNER_WATTS = JOULES_PER_BURN_TICK * PhysicalUnits.TICKS_PER_SECOND;
    public static final long WATTS_PER_SU = 10;
    public static final long JOULES_PER_CALORIE = 4184;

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

    /** A fuel's energy in furnace burn ticks, as joules (coal's 1600: "4 MJ"). */
    public static String burnTicks(double ticks) {
        return format(ticks * JOULES_PER_BURN_TICK, "J");
    }

    /** The burn ticks a fuel of this many joules lasts in a burner (4 MJ: 1600). */
    public static int burnTicksOf(double joules) {
        return (int) Math.round(joules / JOULES_PER_BURN_TICK);
    }

    /** A Create stress amount in su, as watts ("2.56 kW" for 256 su). */
    public static String stress(double su) {
        return format(su * WATTS_PER_SU, "W");
    }

    /** A burner's draw, as watts ("50 kW"). */
    public static String burner() {
        return format(BURNER_WATTS, "W");
    }

    /** One shared SI prefix for a scale, including the exact figures at its limits. */
    static PhysicalUnits.Scale scale(BigDecimal extent, long multiplier, String unit) {
        // A long just below a prefix boundary can round up when widened to a double.
        BigDecimal value = extent.multiply(BigDecimal.valueOf(multiplier));
        int exponent = value.signum() == 0 ? 0 : value.precision() - value.scale() - 1;
        int index = Math.clamp(exponent / 3, 0, PREFIXES.length - 1);
        return new PhysicalUnits.Scale(PREFIXES[index] + unit, BigDecimal.valueOf(multiplier, index * 3));
    }

    /** Three significant figures and an SI prefix ("512 J", "1.23 kJ"). */
    public static String format(double value, String unit) {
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
