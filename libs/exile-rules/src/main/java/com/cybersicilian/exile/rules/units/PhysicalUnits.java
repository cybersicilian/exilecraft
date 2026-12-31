package com.cybersicilian.exile.rules.units;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/**
 * Display scales for a reading, its limit and the marks between them. Choose a scale from
 * the full range once so the numbers on a dial share one suffix. Never convert a control,
 * threshold or quantity in storage. A game second is 20 ticks, a block spans one metre
 * and a bucket holds 1,000 mB. Rotation speed stays in RPM, distinct from shaft power.
 */
public final class PhysicalUnits {
    public static final int TICKS_PER_SECOND = 20;
    public static final int MB_PER_BUCKET = 1000;
    public static final Scale KILOWATTS = new Scale("kW", BigDecimal.valueOf(EnergyUnits.WATTS_PER_FE_PER_TICK, 3));
    public static final Scale KILOJOULES = new Scale("kJ", BigDecimal.valueOf(EnergyUnits.JOULES_PER_FE, 3));
    public static final Scale SECONDS = new Scale("s", BigDecimal.ONE.divide(BigDecimal.valueOf(TICKS_PER_SECOND)));
    public static final Scale FLUID_RATE = new Scale("mB/s", BigDecimal.valueOf(TICKS_PER_SECOND));
    public static final Scale ITEM_RATE = new Scale("items/s", BigDecimal.valueOf(TICKS_PER_SECOND));
    public static final Scale ATMOSPHERES = new Scale("kPa", BigDecimal.valueOf(101325, 3));
    public static final Scale METRES = new Scale("m", BigDecimal.ONE);
    public static final Scale SPEED = new Scale("m/s", BigDecimal.ONE);
    public static final Scale CELSIUS = new Scale("°C", BigDecimal.ONE);
    public static final Scale FLUID = new Scale("mB", BigDecimal.ONE);

    private PhysicalUnits() {}

    /** Exact for integral stocks, costs and adjustments. Rate observations may be fractional. */
    public record Scale(String symbol, BigDecimal factor) {
        public String number(long raw) {
            return number(BigDecimal.valueOf(raw));
        }

        public String number(BigDecimal raw) {
            return plain(raw.multiply(factor));
        }

        public String number(double raw, int places) {
            if (!Double.isFinite(raw)) return "?";
            BigDecimal value = BigDecimal.valueOf(raw).multiply(factor);
            // Do not round an exact cost or a small, non-zero rate away on a compact dial.
            if (raw != Math.rint(raw) && value.scale() > places) {
                BigDecimal rounded = value.setScale(places, RoundingMode.HALF_UP);
                value = rounded.signum() == 0 ? value.round(new java.math.MathContext(2)) : rounded;
            }
            return plain(value);
        }

        public String show(long raw) { return number(raw) + " " + symbol; }
        public String show(double raw, int places) { return number(raw, places) + " " + symbol; }

        public String pair(long raw, long capacity) {
            return number(raw) + " / " + number(capacity) + " " + symbol;
        }

        private static String plain(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }
    }

    private static BigDecimal extent(double raw) {
        return Double.isFinite(raw) ? BigDecimal.valueOf(raw) : BigDecimal.ZERO;
    }

    public static Scale energy(long fe) { return energy(BigDecimal.valueOf(fe)); }
    public static Scale energy(double fe) { return energy(extent(fe)); }
    public static Scale energy(BigDecimal fe) {
        return EnergyUnits.scale(fe, EnergyUnits.JOULES_PER_FE, "J");
    }

    public static Scale power(long fePerTick) { return power(BigDecimal.valueOf(fePerTick)); }
    public static Scale power(double fePerTick) { return power(extent(fePerTick)); }
    public static Scale power(BigDecimal fePerTick) {
        return EnergyUnits.scale(fePerTick, EnergyUnits.WATTS_PER_FE_PER_TICK, "W");
    }

    public static Scale shaft(long stress) { return shaft(BigDecimal.valueOf(stress)); }
    public static Scale shaft(double stress) { return shaft(extent(stress)); }
    public static Scale shaft(BigDecimal stress) {
        return EnergyUnits.scale(stress, EnergyUnits.WATTS_PER_SU, "W");
    }

    public static String stored(long fe) { return energy(fe).show(fe); }
    public static String stored(long fe, long capacity) { return energy(Math.max(fe, capacity)).pair(fe, capacity); }
    /** Some endgame stores exceed a long. Use engineering exponents beyond the SI scale. */
    public static String largeStore(BigInteger fe) {
        if (fe.bitLength() < Long.SIZE) return EnergyUnits.joules(fe.doubleValue());
        BigDecimal joules = new BigDecimal(fe).multiply(BigDecimal.valueOf(EnergyUnits.JOULES_PER_FE));
        return joules.round(new java.math.MathContext(4, RoundingMode.HALF_UP)).stripTrailingZeros().toEngineeringString() + " J";
    }

    public static String output(long fePerTick) { return power(fePerTick).show(fePerTick); }
    public static String shaftPower(long su) { return shaft(su).show(su); }
    public static String duration(long ticks) { return SECONDS.show(ticks); }

    /** An editable decimal must describe a whole number of native steps without overflow. */
    public static boolean validStep(BigDecimal amount, int stepsPerUnit) {
        if (stepsPerUnit <= 0 || amount.signum() < 0) return false;
        BigDecimal raw = amount.multiply(BigDecimal.valueOf(stepsPerUnit));
        return raw.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) <= 0 && raw.stripTrailingZeros().scale() <= 0;
    }

    /** Exact planner amounts. A rounded fraction of a bucket can leave a recipe short. */
    public static String fluid(long mb) {
        return mb >= MB_PER_BUCKET && mb % MB_PER_BUCKET == 0 ? mb / MB_PER_BUCKET + " B" : FLUID.show(mb);
    }
}
