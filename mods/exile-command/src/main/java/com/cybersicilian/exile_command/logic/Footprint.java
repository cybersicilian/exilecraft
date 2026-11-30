package com.cybersicilian.exile_command.logic;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * The floor a commander stands on, as columns: the solid blocks at their floor level joined to the one under their
 * feet, flooded no further than {@link #RADIUS} blocks from the post. A commander leans over the sill, so nothing at or
 * below the floor in those columns (the floor itself, the tower or hall under it) blocks their sight, whatever shape
 * the building is. The cap is round the post, not the commander, so a broad platform can't stretch it. Plain numbers:
 * the caller says which columns are solid.
 */
public final class Footprint {
    /** How far from the post the floor can reach. */
    public static final int RADIUS = 6;
    public static final Footprint NONE = new Footprint(Integer.MIN_VALUE, Set.of());

    /** Whether the block at column (x, z) on the floor's level is solid. */
    @FunctionalInterface
    public interface Solid {
        boolean at(int x, int z);
    }

    public final int floorY;
    private final Set<Long> columns;

    private Footprint(int floorY, Set<Long> columns) {
        this.floorY = floorY;
        this.columns = columns;
    }

    /**
     * Floods the floor at level {@code floorY} from column (x, z) across solid columns within {@link #RADIUS} of
     * the post's column (px, pz). Empty when the start isn't solid or is out of reach.
     */
    public static Footprint flood(int x, int z, int floorY, int px, int pz, Solid solid) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        if (near(x, z, px, pz) && solid.at(x, z)) {
            seen.add(key(x, z));
            open.add(new int[] {x, z});
        }
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!open.isEmpty()) {
            int[] c = open.poll();
            for (int[] s : steps) {
                int nx = c[0] + s[0], nz = c[1] + s[1];
                if (near(nx, nz, px, pz) && !seen.contains(key(nx, nz)) && solid.at(nx, nz)) {
                    seen.add(key(nx, nz));
                    open.add(new int[] {nx, nz});
                }
            }
        }
        return seen.isEmpty() ? NONE : new Footprint(floorY, seen);
    }

    /** Whether block (x, y, z) is the floor or under it. */
    public boolean covers(int x, int y, int z) {
        return y <= floorY && columns.contains(key(x, z));
    }

    public int size() {
        return columns.size();
    }

    private static boolean near(int x, int z, int px, int pz) {
        int dx = x - px, dz = z - pz;
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }
}
