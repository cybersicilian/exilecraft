package com.cybersicilian.exile_wilderness.geo.drainage;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Where water runs on one world, worked out from the land alone: which cells carry a stream, which hold a lake and at
 * what height, and the water top every wet cell runs at. Every wet cell drains to the sea along the flood's parents,
 * so every stream and lake reaches it; where the way out climbs (a basin deeper than a lake may stand, or sea-level
 * water shut in by land), the water keeps its level and the carving runs it underground until the land falls away.
 *
 * <ul>
 *   <li><b>Streams</b>: rain falls on every cell (less in dry climates) and gathers downstream; a cell whose catchment
 *   reaches {@code streamArea} carries a stream, wider the more it carries. On a sphere's map each cell's rain counts
 *   the ground it stands for ({@link DrainageGrid#area}), so a catchment near the rim isn't swollen by the map's
 *   stretch and rivers there come out as big as their land (#1616).</li>
 *   <li><b>Lakes</b>: a basin (cells the flood had to fill) holds a lake when a stream runs through it or it is deep
 *   and wide enough, standing at its brim unless that is more than {@code lakeMaxDepth} over its floor or would cover
 *   more than {@code lakeMaxCells}. Sea-level water shut in by land stays at sea level. Each lake drains out at one
 *   outlet, and the dry ground of its basin runs into it ({@link LakeOutlets}).</li>
 *   <li><b>Levels</b>: a wet cell's water top is its fill, never above a lake capped upstream, never above anything
 *   upstream of it, so water only ever runs level or down.</li>
 * </ul>
 * Pure: no Minecraft types.
 */
public final class DrainagePlan {
    /** No water here. */
    public static final int DRY = Integer.MAX_VALUE;

    private final DrainageGrid grid;
    private final DrainageConfig config;
    private final int[] parent;
    private final int[] fill;
    private final float[] catchment;
    /** Each cell's water top when wet, else DRY. */
    private final int[] level;
    /** A lake's water top over the cells of its basin, else DRY. */
    private final int[] lake;
    /** Every cell the flood reached, each before the cell it drains to (heads first). */
    private final int[] heads;
    /** Counts for the log and the info command. */
    public final Stats stats;

    /** The counts, and the length of all the streams in blocks of ground (on the ball, on a sphere's map). */
    public record Stats(int streamCells, int lakes, int lakeCells, int wetCells, int buriedCells, int sealedWaters,
                        double streamLength) {
    }

    private DrainagePlan(DrainageGrid grid, DrainageConfig config, int[] parent, int[] fill, float[] catchment,
                         int[] level, int[] lake, int[] heads, Stats stats) {
        this.grid = grid;
        this.config = config;
        this.parent = parent;
        this.fill = fill;
        this.catchment = catchment;
        this.level = level;
        this.lake = lake;
        this.heads = heads;
        this.stats = stats;
    }

    /**
     * @param rain each cell's share of full rain (0 to 1), or null for full rain everywhere
     */
    public static DrainagePlan solve(DrainageGrid g, float[] rain, DrainageConfig c) {
        PriorityFlood.Result flood = PriorityFlood.run(g);
        int n = g.cells();
        int[] parent = flood.parent();
        int[] fill = flood.fill();
        int[] order = flood.order();
        int sea = g.seaLevel() - 1;
        float[] fall = rainfall(g, rain, c);

        float[] acc = new float[n];
        for (int k = order.length - 1; k >= 0; k--) {
            int cell = order[k];
            if (parent[cell] == PriorityFlood.SEA) {
                continue;
            }
            acc[cell] += fall[cell];
            acc[parent[cell]] += acc[cell];
        }

        int[] lake = new int[n];
        Arrays.fill(lake, DRY);
        int[] basin = new int[n];
        Arrays.fill(basin, -1);
        int lakes = 0;
        int sealed = 0;
        for (int k = 0; k < n; k++) {
            if (basin[k] >= 0 || !inBasin(g, fill, k)) {
                continue;
            }
            Basin b = Basin.trace(g, fill, acc, basin, k, c);
            if (b.top() == DRY) {
                continue;
            }
            lakes++;
            if (b.sealed()) {
                sealed++;
            }
            for (int cell : b.cells()) {
                lake[cell] = b.top();
            }
        }

        // Each lake drains out at one outlet; gather the rain again along the routes that leaves (#1625).
        int[] heads = LakeOutlets.route(g, parent, order, basin,
                k -> lake[k] != DRY && (g.top(k) < lake[k] || g.water(k)));
        Arrays.fill(acc, 0f);
        for (int cell : heads) {
            if (parent[cell] == PriorityFlood.SEA) {
                continue;
            }
            acc[cell] += fall[cell];
            acc[parent[cell]] += acc[cell];
        }

        int[] level = new int[n];
        Arrays.fill(level, DRY);
        int[] inflow = new int[n];
        Arrays.fill(inflow, DRY);
        boolean[] fed = new boolean[n];
        int streams = 0;
        int lakeCells = 0;
        int wet = 0;
        int buried = 0;
        double streamLength = 0;
        for (int cell : heads) {
            if (parent[cell] == PriorityFlood.SEA || fill[cell] <= sea) {
                continue; // open sea, or water already level with it
            }
            boolean stream = acc[cell] >= c.streamArea();
            boolean flooded = lake[cell] != DRY && (g.top(cell) < lake[cell] || g.water(cell));
            if (!stream && !flooded && !fed[cell]) {
                continue;
            }
            int top = Math.min(fill[cell], Math.min(lake[cell], inflow[cell]));
            level[cell] = top;
            wet++;
            if (stream) {
                streams++;
                streamLength += g.step(cell, parent[cell]);
            }
            if (flooded) {
                lakeCells++;
            } else if (c.tunnels(acc[cell], g.top(cell) - top)) {
                buried++;
            }
            int p = parent[cell];
            inflow[p] = Math.min(inflow[p], top);
            fed[p] = true;
        }
        return new DrainagePlan(g, c, parent, fill, acc, level, lake, heads,
                new Stats(streams, lakes, lakeCells, wet, buried, sealed, streamLength));
    }

    /**
     * The rain each cell adds to its catchment, in cells of full rain on the ground: its share of rain (never below
     * the dry floor; full without a rain map) times the ground it stands for.
     */
    private static float[] rainfall(DrainageGrid g, float[] rain, DrainageConfig c) {
        float[] fall = new float[g.cells()];
        for (int k = 0; k < fall.length; k++) {
            double share = rain == null ? 1 : Math.max(c.dryFloor(), rain[k]);
            fall[k] = (float) (g.sphere() > 0 ? share * g.area(k) : share);
        }
        return fall;
    }

    private static boolean inBasin(DrainageGrid g, int[] fill, int k) {
        return fill[k] > g.top(k) && fill[k] > g.seaLevel() - 1;
    }

    /** One basin: the connected cells the flood had to fill, and the water top its lake stands at (DRY for none). */
    private record Basin(int[] cells, int top, boolean sealed) {
        static Basin trace(DrainageGrid g, int[] fill, float[] acc, int[] basin, int start, DrainageConfig c) {
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            int[] cells = new int[16];
            int size = 0;
            queue.add(start);
            basin[start] = start;
            int floor = Integer.MAX_VALUE;
            int brim = Integer.MIN_VALUE;
            boolean water = false;
            boolean fed = false;
            while (!queue.isEmpty()) {
                int k = queue.poll();
                if (size == cells.length) {
                    cells = Arrays.copyOf(cells, size * 2);
                }
                cells[size++] = k;
                floor = Math.min(floor, g.top(k));
                brim = Math.max(brim, fill[k]);
                water |= g.water(k);
                fed |= acc[k] >= c.streamArea();
                int i = g.col(k);
                int j = g.row(k);
                for (int dj = -1; dj <= 1; dj++) {
                    for (int di = -1; di <= 1; di++) {
                        if ((di != 0 || dj != 0) && g.inside(i + di, j + dj)) {
                            int nb = g.index(i + di, j + dj);
                            if (basin[nb] < 0 && inBasin(g, fill, nb)) {
                                basin[nb] = start;
                                queue.add(nb);
                            }
                        }
                    }
                }
            }
            cells = Arrays.copyOf(cells, size);
            if (water) {
                // Sea-level water shut in by land keeps its level and drains under the land.
                return new Basin(cells, g.seaLevel() - 1, true);
            }
            if (!fed && (brim - floor < c.lakeDepth() || size < c.lakeCells())) {
                return new Basin(cells, DRY, false);
            }
            int top = Math.min(brim, floor + c.lakeMaxDepth());
            if (size > c.lakeMaxCells()) {
                int[] tops = new int[size];
                for (int k = 0; k < size; k++) {
                    tops[k] = g.top(cells[k]);
                }
                Arrays.sort(tops);
                top = Math.min(top, tops[c.lakeMaxCells()]);
            }
            top = Math.max(top, floor + 1);
            return new Basin(cells, top, top < brim);
        }
    }

    public DrainageGrid grid() {
        return grid;
    }

    public DrainageConfig config() {
        return config;
    }

    /** The next cell toward the sea, or PriorityFlood.SEA. */
    public int parent(int cell) {
        return parent[cell];
    }

    public int fill(int cell) {
        return fill[cell];
    }

    /** Rain gathered here from upstream and the cell itself, in cells of full rain. */
    public float catchment(int cell) {
        return catchment[cell];
    }

    /** The water top a wet cell runs at, or DRY. */
    public int level(int cell) {
        return level[cell];
    }

    public boolean wet(int cell) {
        return level[cell] != DRY;
    }

    /** The water top of the lake whose basin holds this cell, or DRY. */
    public int lake(int cell) {
        return lake[cell];
    }

    /** True for open sea and water level with it, where every route ends. */
    public boolean sea(int cell) {
        return parent[cell] == PriorityFlood.SEA || fill[cell] <= grid.seaLevel() - 1;
    }

    /** Cells walked from here to the sea along the parents (0 at sea). */
    public int stepsToSea(int cell) {
        int steps = 0;
        for (int c = cell; !sea(c) && steps <= grid.cells(); c = parent[c]) {
            steps++;
        }
        return steps;
    }

    /** Blocks of ground walked from here to the sea along the parents, measured on the ball on a sphere's map. */
    public double distanceToSea(int cell) {
        double blocks = 0;
        int steps = 0;
        for (int c = cell; !sea(c) && steps++ <= grid.cells(); c = parent[c]) {
            blocks += grid.step(c, parent[c]);
        }
        return blocks;
    }

    /** What a cell holds, as a map draws it; the ordinal is the world-map export's code (docs/worldmap.md, #1627). */
    public enum Water { DRY, SEA, LAKE, STREAM, BURIED }

    /**
     * What this cell holds, as {@link #solve} sorted it: SEA for still water level with the sea and open to it (and the
     * open sea past the circle), LAKE where a lake stands over the ground, BURIED where the water runs under more than
     * {@code tunnelCover} blocks of ground and is no river ({@link DrainageConfig#tunnels}), STREAM where any other wet cell runs, else DRY.
     */
    public Water water(int cell) {
        if (sea(cell)) {
            return grid.water(cell) || grid.sink(cell) ? Water.SEA : Water.DRY;
        }
        if (!wet(cell)) {
            return Water.DRY;
        }
        if (lake[cell] != DRY && (grid.top(cell) < lake[cell] || grid.water(cell))) {
            return Water.LAKE;
        }
        return config.tunnels(catchment[cell], grid.top(cell) - level[cell]) ? Water.BURIED : Water.STREAM;
    }

    /** True where a stream runs: catchment enough for one, short of the sea. */
    public boolean stream(int cell) {
        return catchment[cell] >= config.streamArea() && !sea(cell);
    }

    /**
     * Each stream cell's Strahler order (0 off the streams): 1 at a head, rising by one where two streams of the same
     * order meet. How big a river system grows: on a sphere's map it falls off toward the rim with the ground (#1616).
     */
    public int[] orders() {
        int n = grid.cells();
        int[] order = new int[n];
        int[] best = new int[n];
        int[] ties = new int[n];
        for (int cell : heads) {
            if (!stream(cell)) {
                continue;
            }
            int o = best[cell] == 0 ? 1 : ties[cell] >= 2 ? best[cell] + 1 : best[cell];
            order[cell] = o;
            int p = parent[cell];
            if (p < 0 || !stream(p)) {
                continue;
            }
            if (o > best[p]) {
                best[p] = o;
                ties[p] = 1;
            } else if (o == best[p]) {
                ties[p]++;
            }
        }
        return order;
    }

    /** The grid's level array, for persisting alongside the surface (tests compare plans). */
    int[] levels() {
        return level;
    }
}
