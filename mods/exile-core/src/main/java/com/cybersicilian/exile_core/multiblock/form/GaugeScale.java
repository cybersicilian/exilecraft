package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;

/** Display units only. Never turn a stored amount into a rate. */
final class GaugeScale {
    private GaugeScale() {}
    static String energy(Object current, Object capacity) {
        if (current instanceof Number n && capacity instanceof Number c)
            return EnergyUnits.joules(n.doubleValue())+" / "+EnergyUnits.joules(c.doubleValue());
        return "unavailable";
    }

    // Oritech sizes its native tanks in Architectury units, even on Forge.
    private static final class Units {
        private static final long BUCKET=bucket();
        private static long bucket() {
            try {
                var api=Class.forName("dev.architectury.hooks.fluid.FluidStackHooks");
                return ((Number)api.getMethod("bucketAmount").invoke(null)).longValue();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError absent) {
                return 0;
            }
        }
    }
    static String tank(long amount,long capacity) {
        if (Units.BUCKET<=0) return "volume unavailable";
        return millibuckets(amount)+" / "+millibuckets(capacity)+" mB";
    }
    static String millibuckets(long units) {
        return java.math.BigDecimal.valueOf(units).movePointRight(3)
                .divide(java.math.BigDecimal.valueOf(Units.BUCKET),3,java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }
}
