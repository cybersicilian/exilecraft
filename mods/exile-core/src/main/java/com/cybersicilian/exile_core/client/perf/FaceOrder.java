package com.cybersicilian.exile_core.client.perf;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** Prove that FaceBakery's corner sort and UV remap are both identity operations. */
public final class FaceOrder {
    private FaceOrder() {}

    public static boolean canonical(int[] v, Direction side) {
        if (v == null || v.length != 32 || side == null) return false;
        // FaceInfo orders the horizontal pair first on the top and bottom,
        // and the vertical pair first on the four walls.
        return switch (side) {
            case DOWN, UP -> fixed(v, 1) && edge(v, 0, 8, true) && edge(v, 2, 24, side == Direction.UP);
            case NORTH, SOUTH -> fixed(v, 2) && edge(v, 0, 8, side == Direction.SOUTH) && edge(v, 1, 24, false);
            case WEST, EAST -> fixed(v, 0) && edge(v, 2, 8, side == Direction.WEST) && edge(v, 1, 24, false);
        };
    }

    private static boolean fixed(int[] v, int i) {
        int bits = v[i];
        float x = Float.intBitsToFloat(bits);
        // The original extrema start at +/-999. Stay strictly inside those sentinels.
        return bits == v[i+8] && bits == v[i+16] && bits == v[i+24] && x > -999 && x < 999;
    }

    private static boolean edge(int[] v, int i, int mate, boolean ascending) {
        // Opposite corners (0 and 2) span each axis. Their mates must match bit for bit,
        // including signed zero. Nearly coincident corners can select a different UV.
        int a = v[i], b = v[i+16];
        if (a != v[i+mate] || b != v[i+32-mate]) return false;
        float low = Float.intBitsToFloat(ascending ? a : b);
        float high = Float.intBitsToFloat(ascending ? b : a);
        return low > -999 && high < 999 && low < high && !Mth.equal(low, high);
    }
}
