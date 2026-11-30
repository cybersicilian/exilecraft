package com.cybersicilian.exile_wilderness.world.rings;

/**
 * Which chunks lie wholly outside a square border of a given radius round (0, 0). The border keeps blocks -radius to
 * radius - 1 on each axis, so with a radius that is a multiple of 16 the void begins exactly at a chunk edge and no
 * chunk the player can stand in is cut. Plain ints, no Minecraft types, so it is tested without a game.
 */
public final class VoidEdge {
    private VoidEdge() {
    }

    /** True when every block of chunk (chunkX, chunkZ) is outside the border; a radius of 0 or less means none are. */
    public static boolean outside(int radius, int chunkX, int chunkZ) {
        return radius > 0 && (outsideAxis(radius, chunkX) || outsideAxis(radius, chunkZ));
    }

    private static boolean outsideAxis(int radius, int chunk) {
        int min = chunk << 4;
        int max = min + 15;
        return min >= radius || max < -radius;
    }
}
