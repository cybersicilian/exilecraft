package com.cybersicilian.exile.rules.ziggurat;

import com.cybersicilian.exile.rules.world.PatchInterior;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The parkour trial's stepping stones (docs/ziggurat.md § Trials). The room's floor is sinking sand around a few
 * islands of solid floor (the landing, the stair up, the centre); a line of stones runs from the edge of the
 * landing's island to a glyph plate on the open floor's deepest point, the cell farthest from any island or wall, so
 * the stones are the only way there. Higher floors leave wider gaps (one block to floor 7, two to 15, three above)
 * and, from floor 5, set some stones a block higher; a stone is only ever higher than the last across a short jump.
 * Pure grid code: cells are {@code ground[x][z]}, true where the floor is solid.
 */
public final class ParkourCourse {
    /** A stone: its cell, and 0 when its top is level with the floor or 1 when it stands a block higher. */
    public record Stone(int x, int z, int height) {
    }

    /** Longest centre-to-centre hop up onto a higher stone. */
    static final double UP_REACH = 2.6;
    private static final int MAX_STONES = 64;

    private ParkourCourse() {
    }

    /** Blocks of sinking sand between stones. */
    public static int gap(int floor) {
        return Math.min(3, 1 + floor / 8);
    }

    public static boolean raised(int floor) {
        return floor >= 5;
    }

    /** The course from the island holding (fromX, fromZ); the last stone is the goal. Empty when there is no open floor. */
    public static List<Stone> plan(boolean[][] ground, int fromX, int fromZ, long seed, int floor) {
        int w = ground.length, d = ground[0].length;
        boolean[][] open = new boolean[w][d];
        int sx = -1, sz = -1;
        double near = Double.MAX_VALUE;
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                open[x][z] = !ground[x][z];
                double c = Math.hypot(x - w / 2.0, z - d / 2.0);
                if (open[x][z] && c < near) {
                    near = c;
                    sx = x;
                    sz = z;
                }
            }
        }
        if (sx < 0) {
            return List.of();
        }
        PatchInterior.Cell goal = PatchInterior.find(open, sx, sz).orElseThrow();
        int[] start = nearestOnIsland(ground, fromX, fromZ, goal.x(), goal.z());
        Random rnd = new Random(seed * 31 + floor);
        int gap = gap(floor);
        List<Stone> stones = new ArrayList<>();
        int cx = start[0], cz = start[1], height = 0;
        while (stones.size() < MAX_STONES) {
            double toGoal = Math.hypot(goal.x() - cx, goal.z() - cz);
            if (toGoal <= gap + 1.5) {
                stones.add(new Stone(goal.x(), goal.z(), nextHeight(rnd, floor, height, toGoal)));
                return stones;
            }
            List<int[]> options = hops(ground, stones, cx, cz, gap + 0.6, gap + 1.5, goal, toGoal, true);
            if (options.isEmpty()) {
                options = hops(ground, stones, cx, cz, 1.6, 2.5, goal, toGoal, false);
            }
            if (options.isEmpty()) {
                break;
            }
            int[] next = options.get(rnd.nextInt(Math.min(3, options.size())));
            double hop = Math.hypot(next[0] - cx, next[1] - cz);
            height = nextHeight(rnd, floor, height, hop);
            stones.add(new Stone(next[0], next[1], height));
            cx = next[0];
            cz = next[1];
        }
        // Cornered: a plain line of stones a block apart to the goal, so the course can always be finished.
        double toGoal = Math.hypot(goal.x() - cx, goal.z() - cz);
        int steps = (int) Math.ceil(toGoal / 2.0);
        for (int i = 1; i <= steps; i++) {
            int x = (int) Math.round(cx + (goal.x() - cx) * (double) i / steps);
            int z = (int) Math.round(cz + (goal.z() - cz) * (double) i / steps);
            if (!ground[x][z]) {
                stones.add(new Stone(x, z, 0));
            }
        }
        return stones;
    }

    /** Open cells a hop of the given length away that close on the goal, best first. */
    private static List<int[]> hops(boolean[][] ground, List<Stone> placed, int cx, int cz, double min, double max,
                                    PatchInterior.Cell goal, double toGoal, boolean clearOfIslands) {
        List<int[]> out = new ArrayList<>();
        int r = (int) Math.ceil(max);
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                double hop = Math.hypot(x - cx, z - cz);
                if (hop < min || hop > max || x < 1 || z < 1 || x >= ground.length - 1 || z >= ground[0].length - 1
                        || ground[x][z] || Math.hypot(goal.x() - x, goal.z() - z) > toGoal - 0.5
                        || (clearOfIslands && touchesGround(ground, x, z)) || nearStone(placed, x, z)) {
                    continue;
                }
                out.add(new int[] {x, z});
            }
        }
        out.sort(Comparator.comparingDouble(c -> Math.hypot(goal.x() - c[0], goal.z() - c[1])));
        return out;
    }

    private static int nextHeight(Random rnd, int floor, int height, double hop) {
        if (!raised(floor)) {
            return 0;
        }
        int next = rnd.nextInt(2);
        return next > height && hop > UP_REACH ? height : next;
    }

    private static boolean touchesGround(boolean[][] ground, int x, int z) {
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                int nx = x + ox, nz = z + oz;
                if (nx >= 0 && nz >= 0 && nx < ground.length && nz < ground[0].length && ground[nx][nz]) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean nearStone(List<Stone> placed, int x, int z) {
        for (Stone s : placed) {
            if (Math.abs(s.x() - x) <= 1 && Math.abs(s.z() - z) <= 1) {
                return true;
            }
        }
        return false;
    }

    /** The cell of the island holding (fromX, fromZ), four ways, nearest the goal. */
    private static int[] nearestOnIsland(boolean[][] ground, int fromX, int fromZ, int gx, int gz) {
        int w = ground.length, d = ground[0].length;
        boolean[][] seen = new boolean[w][d];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        int[] best = {fromX, fromZ};
        if (fromX >= 0 && fromZ >= 0 && fromX < w && fromZ < d && ground[fromX][fromZ]) {
            queue.add(best);
            seen[fromX][fromZ] = true;
        }
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            if (Math.hypot(gx - c[0], gz - c[1]) < Math.hypot(gx - best[0], gz - best[1])) {
                best = c;
            }
            for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = c[0] + o[0], nz = c[1] + o[1];
                if (nx >= 0 && nz >= 0 && nx < w && nz < d && ground[nx][nz] && !seen[nx][nz]) {
                    seen[nx][nz] = true;
                    queue.add(new int[] {nx, nz});
                }
            }
        }
        return best;
    }
}
