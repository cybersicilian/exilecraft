package com.cybersicilian.exile.rules.power;

/** Integer units, sampled once per game tick. A split apportions the remainder in stable face order. */
public final class OpticalPulse {
    private OpticalPulse() {}

    public static long share(long units, int index, int outputs) {
        if (units < 0 || outputs < 1 || index < 0 || index >= outputs)
            throw new IllegalArgumentException("Invalid optical split");
        return units / outputs + (index < units % outputs ? 1 : 0);
    }

    public static int duration(int ticks) {
        return Math.clamp(ticks, 1, 1200);
    }

    public static boolean clear(long elapsed, int clear, int opaque) {
        return Math.floorMod(elapsed, duration(clear) + duration(opaque)) < duration(clear);
    }
}
