package com.cybersicilian.exile.rules.units;

/** A bank holds one kind of work. A missing extension closes intake until the excess has drained. */
public record Reserve(int capacity, int rate) {
    public Reserve {
        if (capacity <= 0 || rate <= 0) throw new IllegalArgumentException("Invalid reserve");
    }

    /** One share per complete bank, improved by the frame's tier within its family. */
    public Reserve scaled(int tier, int banks) {
        if (tier < 1 || banks < 1) throw new IllegalArgumentException("Invalid bank scale");
        int shares = Math.multiplyExact(tier, banks);
        return new Reserve(Math.multiplyExact(capacity, shares), Math.multiplyExact(rate, shares));
    }

    public int intake(long stored, long offered, int receivedThisTick) {
        return Math.min(intake(stored, offered), Math.max(0, rate - receivedThisTick));
    }

    public int intake(long stored, long offered) {
        return (int) Math.max(0, Math.min(offered, capacity - stored));
    }

    public int outlet(long stored, long requested, int sentThisTick) {
        return (int) Math.max(0, Math.min(Math.min(stored, requested), rate - sentThisTick));
    }

    /** Only draw torque the source can supply. The shaft may be slower than the
     * outlet, and faster inputs never pay for work the bank cannot accept. */
    public int windingLoad(int rpm, int outputRpm, int spareSu) {
        int speed = RotaryDrive.DIRECT.rpm(rpm);
        if (speed == 0 || spareSu <= 0) return 0;
        return Math.min(rate / Math.max(outputRpm, speed), spareSu / speed);
    }

    public int winding(int rpm, int load) {
        return (int) Math.min(rate, (long) RotaryDrive.DIRECT.rpm(rpm) * Math.max(0, load));
    }
}
