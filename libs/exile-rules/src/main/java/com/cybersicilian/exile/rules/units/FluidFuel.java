package com.cybersicilian.exile.rules.units;

/**
 * Liquid and gas fuel by energy (#2502, #35): one fuel table gives each fuel its megajoules per bucket (1000 mB), and
 * an engine's draw follows from its power, so a richer fuel lasts longer in the same engine and a bigger engine burns
 * the same fuel faster. Rotation is priced like everywhere else in the pack: one Create stress unit is
 * {@link EnergyUnits#WATTS_PER_SU} watts.
 */
public final class FluidFuel {
    public static final int MB_PER_BUCKET = PhysicalUnits.MB_PER_BUCKET;
    public static final int TICKS_PER_SECOND = PhysicalUnits.TICKS_PER_SECOND;

    private FluidFuel() {}

    /** Joules in one millibucket of a fuel worth {@code megajoulesPerBucket}. */
    public static double joulesPerMb(double megajoulesPerBucket) {
        return Math.max(0, megajoulesPerBucket) * 1_000_000 / MB_PER_BUCKET;
    }

    /** What an engine turning out {@code watts} burns, in mB a tick; 0 for no power, infinite for a fuel worth nothing. */
    public static double mbPerTick(double watts, double megajoulesPerBucket) {
        if (!(watts > 0)) return 0;
        double perMb = joulesPerMb(megajoulesPerBucket);
        return perMb <= 0 ? Double.POSITIVE_INFINITY : watts / TICKS_PER_SECOND / perMb;
    }

    /** As {@link #mbPerTick(double, double)} for an engine rated in Create stress units (su at its own speed). */
    public static double mbPerTickForStress(double su, double megajoulesPerBucket) {
        return mbPerTick(su * EnergyUnits.WATTS_PER_SU, megajoulesPerBucket);
    }

    /**
     * The energy an engine of {@code watts} spends per kilometre at {@code metresPerSecond}, in megajoules (#2607):
     * joules a second over metres a second is joules a metre, and a kilometre's worth over a million is MJ. Infinite
     * standing still.
     */
    public static double megajoulesPerKm(double watts, double metresPerSecond) {
        if (!(watts > 0)) return 0;
        return metresPerSecond > 0 ? watts / metresPerSecond / 1000 : Double.POSITIVE_INFINITY;
    }

    /** How long a bucket lasts at {@code watts}, in seconds. */
    public static double secondsPerBucket(double watts, double megajoulesPerBucket) {
        return watts > 0 ? Math.max(0, megajoulesPerBucket) * 1_000_000 / watts : Double.POSITIVE_INFINITY;
    }
}
