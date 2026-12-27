package com.cybersicilian.exile_wilderness.entity.drift;

/** Conservative open-water placement contract for the complete house, not just its anchor. */
public final class DriftPlacement {
    public static final int HALF_WIDTH = 5;
    public static final int BELOW = 3;
    public static final int ABOVE = 7;
    public static final int FLOOR_CLEARANCE = 64;
    public static final int TOP_LIMIT = -32;

    @FunctionalInterface
    public interface WaterVolume {
        /** True only for loaded, unobstructed water, including every block in the inclusive volume. */
        boolean isClear(int minX, int minY, int minZ, int maxX, int maxY, int maxZ);
    }

    private DriftPlacement() {}

    /** Unknown floors, arithmetic overflow and partially loaded volumes fail closed. */
    public static boolean canPlace(int x, int y, int z, double floor, double abyssShare, WaterVolume water) {
        if (water == null || !Double.isFinite(floor) || !Double.isFinite(abyssShare) || abyssShare < 0.5
                || (long) y - BELOW <= floor + FLOOR_CLEARANCE || (long) y + ABOVE > TOP_LIMIT
                || x < Integer.MIN_VALUE + HALF_WIDTH || x > Integer.MAX_VALUE - HALF_WIDTH
                || z < Integer.MIN_VALUE + HALF_WIDTH || z > Integer.MAX_VALUE - HALF_WIDTH
                || y < Integer.MIN_VALUE + BELOW || y > Integer.MAX_VALUE - ABOVE) return false;
        return water.isClear(x - HALF_WIDTH, y - BELOW, z - HALF_WIDTH,
                x + HALF_WIDTH, y + ABOVE, z + HALF_WIDTH);
    }
}
