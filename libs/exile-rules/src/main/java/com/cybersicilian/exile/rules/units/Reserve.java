package com.cybersicilian.exile.rules.units;

/** A bank holds one kind of work. A missing extension closes intake until the excess has drained. */
public record Reserve(int capacity, int rate) {
    public Reserve {
        if (capacity <= 0 || rate <= 0) throw new IllegalArgumentException("Invalid reserve");
    }

    public int intake(long stored, long offered) {
        return (int) Math.max(0, Math.min(offered, capacity - stored));
    }

    public int outlet(long stored, long requested, int sentThisTick) {
        return (int) Math.max(0, Math.min(Math.min(stored, requested), rate - sentThisTick));
    }

    public static int winding(int rpm) {
        return RotaryDrive.DIRECT.rpm(rpm) * RotaryDrive.DIRECT.load;
    }
}
