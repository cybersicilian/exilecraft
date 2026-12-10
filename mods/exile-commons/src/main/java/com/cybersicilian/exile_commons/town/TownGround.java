package com.cybersicilian.exile_commons.town;

/**
 * A town's ground (#524): a column, not a sphere. Everything within {@link #radius} blocks of the hall across the
 * ground belongs to the town at any height, so a hilltop post or a mine under the hall is still the town's. The land
 * grows with the town (#2977): a hamlet holds {@link #RADIUS} blocks, and each tier past it {@link #GROWTH} more, so a
 * city holds {@link #MAX_RADIUS}. Exile Command's {@code Territory} draws the same circle. No Minecraft types.
 */
public final class TownGround {
    /** A hamlet's ground: the least land a town holds. */
    public static final int RADIUS = 96;
    /** What each settlement tier past a hamlet adds to the radius. */
    public static final int GROWTH = 32;
    /** The highest tier's (a city's) ground, for searches that must cover any town. */
    public static final int MAX_RADIUS = radius(3);

    private TownGround() {}

    /** The ground of a town of settlement tier {@code tier} (0 hamlet, 1 village, 2 town, 3 city). */
    public static int radius(int tier) {
        return RADIUS + GROWTH * Math.max(0, tier);
    }

    /** Whether (x, z) lies in a hamlet's ground round the hall. */
    public static boolean inColumn(int centerX, int centerZ, int x, int z) {
        return inColumn(centerX, centerZ, x, z, RADIUS);
    }

    /** Whether (x, z) lies within {@code radius} blocks of the hall across the ground. */
    public static boolean inColumn(int centerX, int centerZ, int x, int z, int radius) {
        double dx = x - centerX, dz = z - centerZ;
        return dx * dx + dz * dz <= (double) radius * radius;
    }
}
