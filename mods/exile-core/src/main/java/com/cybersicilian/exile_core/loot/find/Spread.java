package com.cybersicilian.exile_core.loot.find;

import net.minecraft.core.BlockPos;

/**
 * Where a spread find's things lie (docs/loot-finds.md, phase 2; #3324): nine spots on a table top, three by three,
 * each nudged and turned by the place itself, so two spreads never look alike and server and client agree without a
 * word between them. Slot {@code i} lies on spot {@code i % 9}; a spot shows its lowest slot still there, so a
 * crowded spread shows what was underneath as the top things are taken.
 */
public final class Spread {
    public static final int SPOTS = 9;

    private Spread() {}

    /** A spot's place and turn. */
    public record Spot(float x, float z, float yaw) {}

    /** Where spot {@code spot} of the spread at {@code pos} lies: x and z in blocks from the block's corner, yaw in degrees. */
    public static Spot spot(BlockPos pos, int spot) {
        long h = (pos.asLong() * 0x9E3779B97F4A7C15L) ^ (spot * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        float jx = ((h & 0xFF) / 255f - 0.5f) * 2f, jz = ((h >>> 8 & 0xFF) / 255f - 0.5f) * 2f;   // a texel either way
        return new Spot((3 + spot % 3 * 5 + jx) / 16f, (3 + spot / 3 * 5 + jz) / 16f, (h >>> 16 & 0xFFFF) / 65535f * 360f);
    }

    /**
     * The slot lying on top of each spot: {@code there} says whether a slot still has its thing. -1 for a bare spot.
     */
    public static int[] tops(int slots, java.util.function.IntPredicate there) {
        int[] top = new int[SPOTS];
        java.util.Arrays.fill(top, -1);
        for (int i = slots - 1; i >= 0; i--) {
            if (there.test(i)) top[i % SPOTS] = i;
        }
        return top;
    }

    /** The slot whose thing lies nearest a point of the block (x and z in blocks from its corner), or -1 when it is bare. */
    public static int nearest(BlockPos pos, int slots, java.util.function.IntPredicate there, double x, double z) {
        int[] top = tops(slots, there);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int s = 0; s < SPOTS; s++) {
            if (top[s] < 0) continue;
            Spot at = spot(pos, s);
            double d = (at.x() - x) * (at.x() - x) + (at.z() - z) * (at.z() - z);
            if (d < bestD) {
                bestD = d;
                best = top[s];
            }
        }
        return best;
    }
}
