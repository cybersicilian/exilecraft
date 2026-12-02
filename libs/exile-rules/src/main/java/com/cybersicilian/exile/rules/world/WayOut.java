package com.cybersicilian.exile.rules.world;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The way out of a building whose door may not open onto the land: in a pit, on a spire, or over a drop. Walking a
 * block up or down at a time, {@link #openGround} finds the land you could wander off across; when a door's own ground
 * isn't part of it, {@link #plan} finds the cheapest stair from one of its exits to some that is: a straight flight
 * rising or falling no more than a block a step (never under water), or a flight to a stair tower where the land is too
 * steep for one.
 * Pure; the caller reads the land and lays the blocks.
 */
public final class WayOut {
    /** Cells a tower takes past the flight's end: its wall, a five-wide well, its far wall, and the step out of it. */
    public static final int TOWER = 8;
    /** Cells round the ring a tower's stair walks, and how many lie between its way in and its way out. */
    public static final int TURN = 16;
    public static final int HALF_TURN = TURN / 2;
    /** Open ground is at least this many columns, so a ledge at the edge of the survey isn't mistaken for the land. */
    private static final int MIN_OPEN = 256;
    private static final int MOST_DIGGING = 8; // a cell cut or built up further than this costs no more: tunnel or bridge
    private static final int TOWER_COST = 120;
    private static final int TOWER_STEP_COST = 3;
    private static final int LEAST_TOWER = 4;
    private static final int NONE = Integer.MAX_VALUE;
    private static final int NOWHERE = -1 << 20;
    private static final int MOST_TRIES = 64;

    private WayOut() {
    }

    /** The land round the building: each column's top block, and whether that is water, row by row (z, then x). */
    public record Land(int minX, int minZ, int width, int depth, int[] top, boolean[] wet) {
        public Land {
            if (top.length != width * depth || wet.length != top.length) {
                throw new IllegalArgumentException("land of " + width + " by " + depth + " with " + top.length + " columns");
            }
        }

        public boolean has(int x, int z) {
            return x >= minX && x < minX + width && z >= minZ && z < minZ + depth;
        }

        public int index(int x, int z) {
            return (z - minZ) * width + x - minX;
        }

        public int top(int x, int z) {
            return top[index(x, z)];
        }
    }

    /** Where a stair may start: the last cell of the building's own ground, the way it heads, and its handicap. */
    public record Exit(int x, int z, int dx, int dz, int bias) {
    }

    /** Blocks no stair may touch. */
    @FunctionalInterface
    public interface Barred {
        boolean at(int x, int y, int z);
    }

    /**
     * A stair: the floor's height in each cell on from the exit, and the open ground's height where it comes out. With
     * a tower, the tower stands past the last floor and its stair makes up what is left between that and {@code end}.
     */
    public record Way(Exit exit, int[] floors, boolean tower, int end, int cost) {
        /** The floor the way reaches after {@code k} cells; 0 is the exit itself. */
        public int floor(Land land, int k) {
            return k == 0 ? land.top(exit.x(), exit.z()) : floors[k - 1];
        }
    }

    /** The columns you could walk off across: those joined, a block's rise at a time, to plenty of land out at the edge. */
    public static boolean[] openGround(Land land) {
        boolean[] open = new boolean[land.top.length];
        boolean[] seen = new boolean[open.length];
        int[] queue = new int[open.length];
        for (int from = 0; from < open.length; from++) {
            if (seen[from]) {
                continue;
            }
            int n = 0;
            boolean edge = false;
            seen[from] = true;
            queue[n++] = from;
            for (int at = 0; at < n; at++) {
                int i = queue[at];
                int x = i % land.width;
                int z = i / land.width;
                edge |= x == 0 || z == 0 || x == land.width - 1 || z == land.depth - 1;
                if (x > 0) n = step(land, seen, queue, n, i, i - 1);
                if (x < land.width - 1) n = step(land, seen, queue, n, i, i + 1);
                if (z > 0) n = step(land, seen, queue, n, i, i - land.width);
                if (z < land.depth - 1) n = step(land, seen, queue, n, i, i + land.width);
            }
            if (edge && n >= MIN_OPEN) {
                for (int at = 0; at < n; at++) {
                    open[queue[at]] = true;
                }
            }
        }
        return open;
    }

    private static int step(Land land, boolean[] seen, int[] queue, int n, int from, int to) {
        if (seen[to] || Math.abs(land.top[from] - land.top[to]) > 1) {
            return n;
        }
        seen[to] = true;
        queue[n] = to;
        return n + 1;
    }

    /**
     * The cheapest way from any of the exits to open ground, if there is one within the land. The ground past its end
     * still leads out with the stair standing: a stair's own cut and walls can part a landing from the land.
     */
    public static Optional<Way> plan(Land land, boolean[] open, List<Exit> exits, Barred barred) {
        boolean[] landings = open.clone();
        for (int tries = 0; tries < MOST_TRIES; tries++) {
            Way best = null;
            for (Exit exit : exits) {
                Way way = from(land, landings, exit, barred);
                if (way != null && (best == null || way.cost < best.cost)) {
                    best = way;
                }
            }
            if (best == null) {
                return Optional.empty();
            }
            int past = past(land, best);
            if (openGround(standing(land, best))[past]) {
                return Optional.of(best);
            }
            landings[past] = false;
        }
        return Optional.empty();
    }

    /** The column a way lets out on: the one past a flight's last, or past a tower's step out. */
    private static int past(Land land, Way way) {
        int k = way.floors.length + (way.tower ? TOWER : 0) + 1;
        return land.index(way.exit.x + k * way.exit.dx, way.exit.z + k * way.exit.dz);
    }

    /** The land with the stair on it: nowhere the stair stands counts as ground. */
    private static Land standing(Land land, Way way) {
        int[] top = land.top.clone();
        int n = way.floors.length;
        for (int k = 1; k <= n + (way.tower ? TOWER : 0); k++) {
            int half = k > n && k < n + TOWER ? 3 : 2;
            for (int side = -half; side <= half; side++) {
                int x = way.exit.x + k * way.exit.dx - side * way.exit.dz;
                int z = way.exit.z + k * way.exit.dz + side * way.exit.dx;
                if (land.has(x, z)) {
                    top[land.index(x, z)] = NOWHERE;
                }
            }
        }
        return new Land(land.minX, land.minZ, land.width, land.depth, top, land.wet);
    }

    /** Whether a tower's stair can make up this height: long enough to be worth it, and never too low over itself. */
    static boolean towerFits(int rise) {
        int over = rise % TURN;
        return rise >= LEAST_TOWER && (over < HALF_TURN || over >= HALF_TURN + 4);
    }

    /** Cells a tower's stair walks round its ring to make up {@code rise} and stand level at the way out. */
    public static int towerWalk(int rise) {
        int walk = HALF_TURN;
        while (walk <= rise) {
            walk += TURN;
        }
        return walk;
    }

    /** The cheapest way on from one exit: every floor reachable a block's rise a step, cell by cell. */
    private static Way from(Land land, boolean[] open, Exit e, Barred barred) {
        int length = 0;
        while (land.has(e.x + (length + 1) * e.dx, e.z + (length + 1) * e.dz)) {
            length++;
        }
        int base = land.top(e.x, e.z) - length; // the lowest floor a flight could come to
        int[][] cost = new int[length + 1][2 * length + 1];
        int[][] rise = new int[length + 1][2 * length + 1];
        for (int[] row : cost) {
            Arrays.fill(row, NONE);
        }
        cost[0][length] = 0;
        int best = NONE;
        int bestK = 0;
        int bestI = 0;
        boolean tower = false;
        for (int k = 0; k <= length; k++) {
            int x = e.x + k * e.dx;
            int z = e.z + k * e.dz;
            for (int i = 0; i <= 2 * length; i++) {
                int c = cost[k][i];
                if (c >= best) {
                    continue;
                }
                int h = base + i;
                // A flight down ends in a step standing on its last floor, too high over ground lower still.
                if (k > 0 && k < length && land.top(x, z) == h && lands(land, open, x, z, e)
                        && (rise[k][i] >= 0 || land.top(x + e.dx, z + e.dz) >= h)) {
                    best = c;
                    bestK = k;
                    bestI = i;
                    tower = false;
                    continue;
                }
                int t = towerCost(land, open, e, k, h, length, barred);
                if (t != NONE && c + t < best) {
                    best = c + t;
                    bestK = k;
                    bestI = i;
                    tower = true;
                }
                if (k == length) {
                    continue;
                }
                int nx = x + e.dx;
                int nz = z + e.dz;
                for (int d = -1; d <= 1; d++) {
                    int ni = i + d;
                    boolean flooded = land.wet[land.index(nx, nz)] && h + d < land.top(nx, nz);
                    if (ni < 0 || ni > 2 * length || flooded || barred.at(nx, h + d - 1, nz)) {
                        continue;
                    }
                    int nc = c + 1 + Math.abs(d) + Math.min(MOST_DIGGING, Math.abs(land.top(nx, nz) - h - d));
                    if (nc < cost[k + 1][ni]) {
                        cost[k + 1][ni] = nc;
                        rise[k + 1][ni] = d;
                    }
                }
            }
        }
        if (best == NONE) {
            return null;
        }
        int[] floors = new int[bestK];
        for (int k = bestK, i = bestI; k > 0; k--) {
            floors[k - 1] = base + i;
            i -= rise[k][i];
        }
        int out = bestK + (tower ? TOWER : 0);
        return new Way(e, floors, tower, land.top(e.x + out * e.dx, e.z + out * e.dz), best + e.bias);
    }

    /** Whether a way may come out here: on dry ground, and on from it to open ground, a block's rise at most. */
    private static boolean lands(Land land, boolean[] open, int x, int z, Exit e) {
        int here = land.index(x, z);
        int on = land.index(x + e.dx, z + e.dz);
        return open[on] && !land.wet[here] && !land.wet[on] && Math.abs(land.top[on] - land.top[here]) <= 1;
    }

    private static int towerCost(Land land, boolean[] open, Exit e, int k, int h, int length, Barred barred) {
        if (k + TOWER >= length) {
            return NONE;
        }
        int x = e.x + (k + TOWER) * e.dx;
        int z = e.z + (k + TOWER) * e.dz;
        int end = land.top(x, z);
        if (!lands(land, open, x, z, e) || !towerFits(Math.abs(end - h))) {
            return NONE;
        }
        int cx = e.x + (k + TOWER / 2) * e.dx;
        int cz = e.z + (k + TOWER / 2) * e.dz;
        int foot = Math.min(h, end) - 1;
        for (int sx = -1; sx <= 1; sx++) {
            for (int sz = -1; sz <= 1; sz++) {
                if (barred.at(cx + 3 * sx, foot, cz + 3 * sz)) {
                    return NONE;
                }
            }
        }
        return TOWER_COST + TOWER_STEP_COST * Math.abs(end - h);
    }
}
