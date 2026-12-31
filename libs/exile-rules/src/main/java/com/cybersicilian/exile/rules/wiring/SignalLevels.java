package com.cybersicilian.exile.rules.wiring;

/** One four-bit signal per wire colour. A zero level also means off for switches and actuators. */
public record SignalLevels(int packed) {
    public static final SignalLevels OFF = new SignalLevels(0);
    public static final int FULL = 15;

    public SignalLevels {
        packed &= 0xffff;
    }

    public int get(WireColour colour) {
        return (packed >>> (4 * colour.ordinal())) & FULL;
    }

    public SignalLevels with(WireColour colour, int level) {
        int shift = 4 * colour.ordinal();
        int next = (packed & ~(FULL << shift)) | (Math.clamp(level, 0, FULL) << shift);
        return next == packed ? this : new SignalLevels(next);
    }

    /** Old saves have one bit per colour. An active strand supplied full strength. */
    public static SignalLevels fromLit(int bits) {
        SignalLevels result = OFF;
        for (WireColour c : WireColour.values()) {
            if ((bits & (1 << c.ordinal())) != 0) result = result.with(c, FULL);
        }
        return result;
    }
}
