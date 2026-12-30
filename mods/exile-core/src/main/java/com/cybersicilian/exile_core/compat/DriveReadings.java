package com.cybersicilian.exile_core.compat;

/** Read the last values Create sent to the part, including any temporary Kick Start.
 * Inspecting a drive must never rebuild the network or walk all its members.
 */
public interface DriveReadings {
    /** Drive one idle consumer locally. Never inject torque into its whole network. */
    default boolean exile$crank() { return false; }
    float exile$stress();
    float exile$capacity();
    float exile$speed();
    boolean exile$overloaded();

    default int exile$spare() {
        return (int) Math.floor(Math.max(0, exile$capacity() - exile$stress()));
    }

    enum Reading { IDLE, OVERLOADED, RESERVE, PASSING, BLOCKED }

    default Reading exile$reading(boolean clutch, boolean uncoupled) {
        if (exile$overloaded()) return Reading.OVERLOADED;
        if (exile$speed() == 0) return Reading.IDLE;
        if (!clutch) return Reading.RESERVE;
        return uncoupled ? Reading.BLOCKED : Reading.PASSING;
    }
}
