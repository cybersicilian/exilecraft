package com.cybersicilian.exile_wilderness.geo;

import java.util.ArrayDeque;

/**
 * Whether a spot lies within walls, read from a plan of what stands at head height. Gates, doors and breaches up to
 * {@link #GAP} blocks wide count as shut; the ground reached from the spot must be closed in, at least {@link #ROOM}
 * blocks of it, and most of what closes it must be built, so a hollow in a hill is not a court.
 */
public final class Enclosure {
    /** The widest opening a wall may have and still be a wall. */
    public static final int GAP = 4;
    /** The least ground, in blocks, that makes a place of its own: a hut's one room is less. */
    public static final int ROOM = 40;
    /** The share of the bounds that must be built and not natural ground. */
    public static final double BUILT = 0.6;

    /** What stands at a spot of the plan, at head height. */
    public static final byte OPEN = 0, NATURAL = 1, WALL = 2;

    private Enclosure() {
    }

    /** Whether {@code (x, z)} of the plan ({@code plan[x][z]}, its edge open country) lies within walls. */
    public static boolean within(byte[][] plan, int x, int z) {
        int w = plan.length, d = plan[0].length;
        if (x < 0 || z < 0 || x >= w || z >= d) {
            return false;
        }
        boolean[][] shut = shut(plan);
        if (shut[x][z]) {
            return false; // in a wall, a gate or a passage: ask again in the open
        }
        boolean[][] seen = new boolean[w][d];
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        todo.add(new int[] {x, z});
        seen[x][z] = true;
        int area = 0, built = 0, bounds = 0;
        while (!todo.isEmpty()) {
            int[] at = todo.poll();
            area++;
            for (int side = 0; side < 4; side++) {
                int nx = at[0] + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = at[1] + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= w || nz >= d) {
                    return false; // out into the country
                }
                if (shut[nx][nz]) {
                    if (plan[nx][nz] != OPEN) {
                        bounds++;
                        if (plan[nx][nz] == WALL) built++;
                    }
                } else if (!seen[nx][nz]) {
                    seen[nx][nz] = true;
                    todo.add(new int[] {nx, nz});
                }
            }
        }
        return area >= ROOM && built >= BUILT * bounds && built > 0;
    }

    /** The walls with every opening up to {@link #GAP} wide, between two of them in one line, closed. */
    private static boolean[][] shut(byte[][] plan) {
        int w = plan.length, d = plan[0].length;
        boolean[][] out = new boolean[w][d];
        for (int x = 0; x < w; x++) {
            int last = -1;
            for (int z = 0; z < d; z++) {
                if (plan[x][z] == OPEN) continue;
                if (last >= 0 && z - last - 1 <= GAP) for (int k = last; k < z; k++) out[x][k] = true;
                out[x][z] = true;
                last = z;
            }
        }
        for (int z = 0; z < d; z++) {
            int last = -1;
            for (int x = 0; x < w; x++) {
                if (plan[x][z] == OPEN) continue;
                if (last >= 0 && x - last - 1 <= GAP) for (int k = last; k < x; k++) out[k][z] = true;
                last = x;
            }
        }
        return out;
    }
}
