package com.cybersicilian.exile_commons.town;

/**
 * A town's ground (#524): a column, not a sphere. Everything within {@link #RADIUS} blocks of the hall across the
 * ground belongs to the town at any height, so a hilltop post or a mine under the hall is still the town's. Exile
 * Command's {@code Territory} draws the same circle. No Minecraft types.
 */
public final class TownGround {
    public static final int RADIUS = 96;

    private TownGround() {}

    public static boolean inColumn(int centerX, int centerZ, int x, int z) {
        double dx = x - centerX, dz = z - centerZ;
        return dx * dx + dz * dz <= (double) RADIUS * RADIUS;
    }
}
