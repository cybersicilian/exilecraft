package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.geo.WaterBody.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The plan's water cut into bodies that can carry a name, for the place index (geo/WaterIndex).
 * <ul>
 *   <li>A <b>course</b> is one stream from its source to where it ends: the sea, a lake, or the bigger stream it joins.
 *   At every fork the branch that gathers the most rain keeps the course; the others are courses of their own that end
 *   there. A course that has gathered {@code riverArea} cells of rain by its end is a river, the rest streams.</li>
 *   <li>A <b>lake</b> is one connected run of cells under the same lake top that the carving floods. Water the terrain
 *   already had (sea-level water shut in by land) is left to the place index's own trace, and a run the carving would
 *   barely wet (fewer than {@link #CARVED_NODES} lattice nodes of its footprint under its top, as in jagged peaks where
 *   the plan's cells saw a basin the ground doesn't have) gets no name, so the map never shows a dry lake (#1620).</li>
 * </ul>
 * A course's id is its last cell, a lake's its first cell in grid order, so ids and names depend only on the plan.
 * Pure: no Minecraft types.
 */
public final class Watercourses {
    public static final int NONE = -1;
    /**
     * Ground-lattice nodes (each 8 x 8 columns) of a lake's footprint that must lie under its top for it to be named:
     * fewer, and the carving fills a puddle at most.
     */
    public static final int CARVED_NODES = 2;
    /** Points along a course or over a lake, this many blocks apart. */
    public static final int STEP = 16;

    /** One body: what it is (STREAM, RIVER or LAKE) and its id (a course's last cell, a lake's first). */
    public record Ref(Kind kind, int id) {
    }

    /**
     * A body's shape: where to name it from (its anchor), a point near its middle, points along it every STEP blocks,
     * and its length in blocks (a course's run; a lake's breadth, roughly).
     */
    public record Shape(Ref ref, int anchorX, int anchorZ, int midX, int midZ, int[] xs, int[] zs, int length) {
    }

    private final Channel channel;
    private final DrainagePlan plan;
    private final DrainageGrid grid;
    private final double riverArea;
    private final int[] course;
    private final int[] lake;
    /** The cell upstream that keeps a cell's course (its main branch), or NONE at the source. */
    private final int[] upstream;
    private final int lakeCount;

    private Watercourses(Channel channel, double riverArea, int[] course, int[] lake, int[] upstream) {
        this.channel = channel;
        this.plan = channel.plan();
        this.grid = plan.grid();
        this.riverArea = riverArea;
        this.course = course;
        this.lake = lake;
        this.upstream = upstream;
        int named = 0;
        for (int c = 0; c < lake.length; c++) {
            named += lake[c] == c ? 1 : 0;
        }
        this.lakeCount = named;
    }

    /** How many lakes carry a name: the plan's lakes less the terrain's own water and the runs too small to carve. */
    public int lakeCount() {
        return lakeCount;
    }

    public static Watercourses of(Channel channel, double riverArea) {
        DrainagePlan plan = channel.plan();
        int n = plan.grid().cells();
        int[] upstream = new int[n];
        Arrays.fill(upstream, NONE);
        for (int c = 0; c < n; c++) {
            int p = plan.parent(c);
            if (stream(plan, c) && p >= 0 && stream(plan, p)) {
                int u = upstream[p];
                if (u == NONE || plan.catchment(c) > plan.catchment(u)) {
                    upstream[p] = c;
                }
            }
        }
        int[] course = new int[n];
        Arrays.fill(course, NONE);
        int[] path = new int[64];
        for (int c = 0; c < n; c++) {
            if (!stream(plan, c) || course[c] != NONE) {
                continue;
            }
            int size = 0;
            int end;
            for (int x = c; ; ) {
                if (size == path.length) {
                    path = Arrays.copyOf(path, size * 2);
                }
                path[size++] = x;
                int p = plan.parent(x);
                if (p < 0 || !stream(plan, p) || upstream[p] != x) {
                    end = x;
                    break;
                }
                if (course[p] != NONE) {
                    end = course[p];
                    break;
                }
                x = p;
            }
            for (int k = 0; k < size; k++) {
                course[path[k]] = end;
            }
        }
        return new Watercourses(channel, riverArea, course, lakes(channel), upstream);
    }

    /** True where the plan runs a stream: wet, and not still water in a lake. */
    private static boolean stream(DrainagePlan plan, int c) {
        return plan.wet(c) && (plan.lake(c) == DrainagePlan.DRY || plan.level(c) < plan.lake(c));
    }

    private static boolean flooded(DrainagePlan plan, int c) {
        return plan.lake(c) != DrainagePlan.DRY && plan.grid().top(c) < plan.lake(c);
    }

    /**
     * Each flooded cell's lake id, NONE for the rest, for water the terrain already had and for runs too small to carve.
     */
    private static int[] lakes(Channel channel) {
        DrainagePlan plan = channel.plan();
        DrainageGrid g = plan.grid();
        int n = g.cells();
        int[] lake = new int[n];
        Arrays.fill(lake, NONE);
        boolean[] seen = new boolean[n];
        for (int c = 0; c < n; c++) {
            if (seen[c] || !flooded(plan, c)) {
                continue;
            }
            int[] run = run(plan, c, seen);
            boolean own = true;
            for (int k : run) {
                own &= !g.water(k);
            }
            if (own && carves(channel, run)) {
                for (int k : run) {
                    lake[k] = c;
                }
            }
        }
        return lake;
    }

    /**
     * True when at least {@link #CARVED_NODES} ground-lattice nodes inside the run's shore lie under its top, so the
     * carving fills real water there. Stops at the count: a real lake reads a node or two of the lattice, and only a
     * dry run in rough land reads its whole footprint (nodes the channel's fitting reads anyway, then keeps).
     */
    private static boolean carves(Channel channel, int[] run) {
        DrainagePlan plan = channel.plan();
        DrainageGrid g = plan.grid();
        int per = Math.max(1, g.cell() / TerrainLattice.STEP);
        int wet = 0;
        for (int c : run) {
            int top = plan.lake(c);
            int x0 = g.origin() + g.col(c) * g.cell();
            int z0 = g.origin() + g.row(c) * g.cell();
            for (int b = 0; b < per; b++) {
                for (int a = 0; a < per; a++) {
                    int x = x0 + a * TerrainLattice.STEP + TerrainLattice.STEP / 2;
                    int z = z0 + b * TerrainLattice.STEP + TerrainLattice.STEP / 2;
                    if (channel.lakeAt(x, z) != DrainagePlan.DRY && channel.groundNode(x, z) < top
                            && ++wet >= CARVED_NODES) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** The flooded cells joined to start under the same lake top. */
    private static int[] run(DrainagePlan plan, int start, boolean[] seen) {
        DrainageGrid g = plan.grid();
        int top = plan.lake(start);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> out = new ArrayList<>();
        queue.add(start);
        seen[start] = true;
        while (!queue.isEmpty()) {
            int k = queue.poll();
            out.add(k);
            int i = g.col(k);
            int j = g.row(k);
            for (int dj = -1; dj <= 1; dj++) {
                for (int di = -1; di <= 1; di++) {
                    if ((di != 0 || dj != 0) && g.inside(i + di, j + dj)) {
                        int nb = g.index(i + di, j + dj);
                        if (!seen[nb] && flooded(plan, nb) && plan.lake(nb) == top) {
                            seen[nb] = true;
                            queue.add(nb);
                        }
                    }
                }
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    public Channel channel() {
        return channel;
    }

    private Ref courseRef(int id) {
        return new Ref(plan.catchment(id) >= riverArea ? Kind.RIVER : Kind.STREAM, id);
    }

    /** The body a cell's water belongs to, or null for a dry cell. */
    public Ref of(int cell) {
        if (cell < 0) {
            return null;
        }
        if (course[cell] != NONE) {
            return courseRef(course[cell]);
        }
        return lake[cell] != NONE ? new Ref(Kind.LAKE, lake[cell]) : null;
    }

    /** The body whose water is at (x, z) or within margin blocks of it, nearest first; null when there is none. */
    public Ref at(int x, int z, int margin) {
        Channel.Columns cols = channel.paint(x - margin, z - margin, 2 * margin + 1, 2 * margin + 1);
        Ref best = null;
        int bestD = Integer.MAX_VALUE;
        for (int dz = -margin; dz <= margin; dz++) {
            for (int dx = -margin; dx <= margin; dx++) {
                int d = dx * dx + dz * dz;
                if (d >= bestD) {
                    continue;
                }
                int k = cols.index(x + dx, z + dz);
                Ref r = null;
                int run = cols.level[k] == DrainagePlan.DRY ? NONE : courseOf(cols.owner[k]);
                if (run != NONE) {
                    r = courseRef(run);
                } else if (cols.lake[k] != DrainagePlan.DRY) {
                    int c = channel.cellAt(x + dx, z + dz);
                    r = c >= 0 && lake[c] != NONE ? new Ref(Kind.LAKE, lake[c]) : null;
                }
                if (r != null) {
                    best = r;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /**
     * The course a painted column's water belongs to, NONE when none. A reach flowing into a cell is owned by the cell
     * upstream; when that cell has no course (a lake's outlet: wet, but still water at its own level), the water is
     * already the downstream cell's stream, so it takes that cell's course rather than going unnamed (#2562).
     */
    private int courseOf(int owner) {
        if (owner < 0) {
            return NONE;
        }
        if (course[owner] != NONE) {
            return course[owner];
        }
        int down = plan.parent(owner);
        return down >= 0 ? course[down] : NONE;
    }

    /** The nearest body of a kind within radius of (x, z), by its cells' nodes; null when there is none. */
    public Ref nearest(int x, int z, Kind kind, int radius) {
        Ref best = null;
        double bestD = (double) radius * radius;
        for (int c : cellsNear(x, z, radius)) {
            Ref r = of(c);
            if (r == null || r.kind() != kind) {
                continue;
            }
            double[] p = channel.node(c);
            double d = (p[0] - x) * (p[0] - x) + (p[1] - z) * (p[1] - z);
            if (d <= bestD) {
                best = r;
                bestD = d;
            }
        }
        return best;
    }

    /** Every body with a cell within radius of (cx, cz). */
    public Set<Ref> within(int cx, int cz, int radius) {
        Set<Ref> out = new LinkedHashSet<>();
        for (int c : cellsNear(cx, cz, radius)) {
            Ref r = of(c);
            if (r != null) {
                out.add(r);
            }
        }
        return out;
    }

    private int[] cellsNear(int x, int z, int radius) {
        int i0 = Math.max(0, grid.cellOf(x - radius));
        int i1 = Math.min(grid.size() - 1, grid.cellOf(x + radius));
        int j0 = Math.max(0, grid.cellOf(z - radius));
        int j1 = Math.min(grid.size() - 1, grid.cellOf(z + radius));
        double r2 = (double) radius * radius + (double) grid.cell() * grid.cell();
        int[] out = new int[Math.max(0, (i1 - i0 + 1) * (j1 - j0 + 1))];
        int size = 0;
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                double dx = grid.centre(i) - x;
                double dz = grid.centre(j) - z;
                if (dx * dx + dz * dz <= r2) {
                    out[size++] = grid.index(i, j);
                }
            }
        }
        return Arrays.copyOf(out, size);
    }

    /** A course's cells from its end up to its source. */
    public int[] cells(int courseId) {
        int[] out = new int[16];
        int size = 0;
        for (int x = courseId; x != NONE && course[x] == courseId; x = upstream[x]) {
            if (size == out.length) {
                out = Arrays.copyOf(out, size * 2);
            }
            out[size++] = x;
        }
        return Arrays.copyOf(out, size);
    }

    /**
     * True for a headwater: a course's first cell, where no wet cell flows in, so its stream rises at the cell's node
     * ({@link Channel}). A course that leaves a lake's outlet has the lake above it and no headwater.
     */
    public boolean headwater(int cell) {
        if (cell < 0 || course[cell] == NONE || upstream[cell] != NONE) {
            return false;
        }
        int i = grid.col(cell);
        int j = grid.row(cell);
        for (int dj = -1; dj <= 1; dj++) {
            for (int di = -1; di <= 1; di++) {
                if ((di != 0 || dj != 0) && grid.inside(i + di, j + dj)) {
                    int u = grid.index(i + di, j + dj);
                    if (plan.parent(u) == cell && plan.wet(u)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * The springs of the headwaters whose spring lies in a box (#1580, #1582): for each, the column {@code back} blocks
     * up the slope from the node its stream rises at (against the way it runs), so a spring standing there spills into
     * the stream's first water at its foot. Each is {x, z}.
     */
    public List<int[]> springs(int x0, int z0, int w, int h, double back) {
        List<int[]> out = new ArrayList<>();
        double margin = grid.cell() * (1 + plan.config().jitter()) + back + 1;
        int i0 = Math.max(0, grid.cellOf((int) Math.floor(x0 - margin)));
        int i1 = Math.min(grid.size() - 1, grid.cellOf((int) Math.ceil(x0 + w + margin)));
        int j0 = Math.max(0, grid.cellOf((int) Math.floor(z0 - margin)));
        int j1 = Math.min(grid.size() - 1, grid.cellOf((int) Math.ceil(z0 + h + margin)));
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                int c = grid.index(i, j);
                if (!headwater(c)) {
                    continue;
                }
                double[] node = channel.node(c);
                double[] way = channel.toward(c, plan.parent(c));
                int x = (int) Math.floor(node[0] - way[0] * back);
                int z = (int) Math.floor(node[1] - way[1] * back);
                if (x >= x0 && x < x0 + w && z >= z0 && z < z0 + h) {
                    out.add(new int[] {x, z});
                }
            }
        }
        return out;
    }

    /** A bend turns at least this much between a cell's inflow and outflow (cosine: about 50 degrees). */
    public static final double BEND = 0.64;
    /** A straight run turns at most this much (cosine: about 18 degrees). */
    public static final double STRAIGHT = 0.95;

    /**
     * The nodes of a box's stream cells, mid-course (water flows in from upstream and on to a stream below), that run
     * straight ({@code bends} false: a beaver's reach) or bend hard ({@code bends} true: a cut bank on the outer side),
     * from the plan alone (#1671). Rivers are left out: their water is too wide for either. Each is {x, z, cell}.
     */
    public List<int[]> reaches(int x0, int z0, int w, int h, boolean bends) {
        List<int[]> out = new ArrayList<>();
        double margin = grid.cell() * (1 + plan.config().jitter()) + 1;
        int i0 = Math.max(0, grid.cellOf((int) Math.floor(x0 - margin)));
        int i1 = Math.min(grid.size() - 1, grid.cellOf((int) Math.ceil(x0 + w + margin)));
        int j0 = Math.max(0, grid.cellOf((int) Math.floor(z0 - margin)));
        int j1 = Math.min(grid.size() - 1, grid.cellOf((int) Math.ceil(z0 + h + margin)));
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                int c = grid.index(i, j);
                double[][] ways = ways(c);
                if (ways == null) {
                    continue;
                }
                double cos = ways[0][0] * ways[1][0] + ways[0][1] * ways[1][1];
                if (bends ? cos > BEND : cos < STRAIGHT) {
                    continue;
                }
                double[] node = channel.node(c);
                int x = (int) Math.floor(node[0]);
                int z = (int) Math.floor(node[1]);
                if (x >= x0 && x < x0 + w && z >= z0 && z < z0 + h) {
                    out.add(new int[] {x, z, c});
                }
            }
        }
        return out;
    }

    /**
     * A mid-course stream cell's way in (from its main upstream cell's node to its own) and way out (to its parent's),
     * each a unit {x, z}; null at a source, a mouth, a lake, or on a river.
     */
    public double[][] ways(int cell) {
        if (cell < 0 || course[cell] == NONE || upstream[cell] == NONE || courseRef(course[cell]).kind() != Kind.STREAM) {
            return null;
        }
        int p = plan.parent(cell);
        if (p < 0 || !stream(plan, p)) {
            return null;
        }
        double[] in = channel.toward(upstream[cell], cell);
        double[] out = channel.toward(cell, p);
        return in[0] == 0 && in[1] == 0 || out[0] == 0 && out[1] == 0 ? null : new double[][] {in, out};
    }

    /** Each named lake's middle cell (its cell nearest the mean of its cells) and how many cells it covers, by id. */
    private volatile java.util.Map<Integer, int[]> middles;

    /**
     * The middles of the small named lakes (at most {@code maxCells} cells) whose middle cell's centre lies in a box
     * (#1580): there a kettle pond or a crater lake gives the lake its bed and rim. Each is {x, z}.
     */
    public List<int[]> smallLakes(int x0, int z0, int w, int h, int maxCells) {
        java.util.Map<Integer, int[]> mids = middles();
        List<int[]> out = new ArrayList<>();
        int i0 = Math.max(0, grid.cellOf(x0));
        int i1 = Math.min(grid.size() - 1, grid.cellOf(x0 + w - 1));
        int j0 = Math.max(0, grid.cellOf(z0));
        int j1 = Math.min(grid.size() - 1, grid.cellOf(z0 + h - 1));
        for (int j = j0; j <= j1; j++) {
            for (int i = i0; i <= i1; i++) {
                int c = grid.index(i, j);
                int[] mid = lake[c] == NONE ? null : mids.get(lake[c]);
                if (mid == null || mid[0] != c || mid[1] > maxCells) {
                    continue;
                }
                int x = (int) Math.floor(grid.centre(i));
                int z = (int) Math.floor(grid.centre(j));
                if (x >= x0 && x < x0 + w && z >= z0 && z < z0 + h) {
                    out.add(new int[] {x, z});
                }
            }
        }
        return out;
    }

    /** {@link #middles}, worked out over the whole grid on the first ask (the same on every thread). */
    private java.util.Map<Integer, int[]> middles() {
        java.util.Map<Integer, int[]> m = middles;
        if (m != null) {
            return m;
        }
        java.util.Map<Integer, double[]> sums = new java.util.HashMap<>(); // id -> {sum col, sum row, count}
        for (int c = 0; c < lake.length; c++) {
            if (lake[c] != NONE) {
                double[] s = sums.computeIfAbsent(lake[c], k -> new double[3]);
                s[0] += grid.col(c);
                s[1] += grid.row(c);
                s[2]++;
            }
        }
        java.util.Map<Integer, int[]> built = new java.util.HashMap<>();
        java.util.Map<Integer, Double> best = new java.util.HashMap<>();
        for (int c = 0; c < lake.length; c++) {
            if (lake[c] == NONE) {
                continue;
            }
            double[] s = sums.get(lake[c]);
            double dx = grid.col(c) - s[0] / s[2];
            double dz = grid.row(c) - s[1] / s[2];
            double d = dx * dx + dz * dz;
            Double had = best.get(lake[c]);
            if (had == null || d < had) {
                best.put(lake[c], d);
                built.put(lake[c], new int[] {c, (int) s[2]});
            }
        }
        middles = built;
        return built;
    }

    /** Blocks of ground per block of map between two cells: 1 on flat ground, less near a sphere's rim (#1616). */
    private double ground(int from, int to) {
        double map = Math.hypot(grid.col(to) - grid.col(from), grid.row(to) - grid.row(from)) * grid.cell();
        return map == 0 ? 1 : grid.step(from, to) / map;
    }

    /**
     * A body's shape: a course traced node to node from its end, a lake by its cells' centres. Its length is in blocks
     * of ground (a course's run; a lake's breadth, roughly).
     */
    public Shape shape(Ref ref) {
        List<int[]> points = new ArrayList<>();
        int length;
        int[] mid;
        double[] anchor;
        if (ref.kind() == Kind.LAKE) {
            int[] run = run(plan, ref.id(), new boolean[grid.cells()]);
            for (int c : run) {
                points.add(new int[] {(int) Math.floor(grid.centre(grid.col(c))), (int) Math.floor(grid.centre(grid.row(c)))});
            }
            double ground = 0; // in cells of ground: on a sphere's map a cell near the rim stands for less (#1616)
            for (int c : run) {
                ground += grid.area(c);
            }
            length = (int) Math.round(Math.sqrt(ground) * grid.cell());
            mid = points.get(points.size() / 2);
            anchor = new double[] {grid.centre(grid.col(ref.id())), grid.centre(grid.row(ref.id()))};
        } else {
            int[] cells = cells(ref.id());
            double run = 0;
            double[] prev = channel.node(cells[0]);
            points.add(new int[] {(int) Math.floor(prev[0]), (int) Math.floor(prev[1])});
            double carry = 0;
            for (int k = 1; k < cells.length; k++) {
                double[] next = channel.node(cells[k]);
                double seg = Math.hypot(next[0] - prev[0], next[1] - prev[1]);
                for (double s = STEP - carry; s <= seg; s += STEP) {
                    double t = s / seg;
                    points.add(new int[] {(int) Math.floor(prev[0] + (next[0] - prev[0]) * t),
                            (int) Math.floor(prev[1] + (next[1] - prev[1]) * t)});
                }
                carry = (carry + seg) % STEP;
                run += seg * ground(cells[k - 1], cells[k]);
                prev = next;
            }
            length = (int) Math.round(Math.max(run, grid.cell())); // a one-cell course still runs its cell
            mid = points.get(points.size() / 2);
            anchor = channel.node(ref.id());
        }
        int[] xs = new int[points.size()];
        int[] zs = new int[points.size()];
        for (int k = 0; k < xs.length; k++) {
            xs[k] = points.get(k)[0];
            zs[k] = points.get(k)[1];
        }
        return new Shape(ref, (int) Math.floor(anchor[0]), (int) Math.floor(anchor[1]), mid[0], mid[1], xs, zs, length);
    }
}
