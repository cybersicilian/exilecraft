package com.cybersicilian.exile.rules.defence;

/**
 * What a listening drum makes of a sapper's dig (docs/invasions-and-defense.md, the listening drum; #1907): it hears a
 * block dug within {@link #RANGE} blocks, turns its needle to point at it, and gives a signal that is strongest close by
 * and lasts {@link #HOLD} ticks after the last dig it heard. No Minecraft types: Exile Core's {@code ListeningDrums}
 * asks.
 */
public final class Listening {
    /** How far a drum hears digging, in blocks. */
    public static final int RANGE = 24;
    /** How long a drum's signal lasts after the last dig it heard, in ticks: a sapper digs a block in one to four seconds. */
    public static final int HOLD = 100;

    private Listening() {
    }

    /** Whether a drum hears a dig {@code dx}, {@code dy}, {@code dz} blocks from it. */
    public static boolean hears(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz <= (double) RANGE * RANGE;
    }

    /** The signal for a dig {@code distance} blocks off: 15 at the drum, falling to 1 at the edge of its range, 0 past it. */
    public static int signal(double distance) {
        if (distance < 0) throw new IllegalArgumentException("a distance is never negative");
        if (distance > RANGE) return 0;
        return Math.max(1, 15 - (int) Math.floor(distance * 14 / RANGE));
    }

    /**
     * How far the needle turns to point at a dig {@code dx} east and {@code dz} south of the drum, as a share of a turn
     * anticlockwise from north seen from above (the way Exile Core's moving parts turn): north 0, west 0.25, south 0.5,
     * east 0.75. A dig straight under the drum leaves it at north.
     */
    public static float turn(double dx, double dz) {
        if (dx == 0 && dz == 0) return 0;
        double share = Math.atan2(-dx, -dz) / (2 * Math.PI);
        return (float) (share - Math.floor(share));
    }
}
