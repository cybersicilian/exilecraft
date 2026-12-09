package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * Where lava runs on one world (docs/worldgen.md § Lava; Ian, 2026-12-07: "lava streams for volcanoes or other
 * accents"). Vents stand on the summits of vent biomes (a cell higher than its eight neighbours, well over the sea);
 * each sends up to {@link LavaConfig#flows} flows down its flanks, each starting down its own side and then following
 * the drainage plan's way to the sea, the way water would go. Lava never climbs, and a flow ends one of three ways:
 * <ul>
 *   <li>{@link End#QUENCHED}: the next cell holds water (a stream, a lake, the sea); the flow's front cools into a
 *   tongue of black rock running down to it, so lava never touches the water;</li>
 *   <li>{@link End#JOINED}: the next cell already carries another flow no higher than this one, and runs on in it;</li>
 *   <li>{@link End#COOLED}: it has run its length (a few cells, seeded), or the way ahead climbs; its front is a lobe
 *   of cooled rock.</li>
 * </ul>
 * Lava is finite like every fluid in the pack: nothing feeds it, so a bucket empties a channel for good.
 * Pure: no Minecraft types.
 */
public final class LavaPlan {
    /** How a flow ends. */
    public enum End { QUENCHED, JOINED, COOLED }

    /**
     * One flow: its cells from the vent down, the lava top in each (never rising), how it ends and the cell past its
     * last it ends toward (the water, the flow it joins, the cell it cooled short of), or -1.
     */
    public record Flow(int id, int[] cells, int[] levels, End end, int next) {
    }

    private final DrainagePlan plan;
    private final LavaConfig config;
    private final List<Flow> flows;
    private final int[] level;
    private final int vents;

    private LavaPlan(DrainagePlan plan, LavaConfig config, List<Flow> flows, int[] level, int vents) {
        this.plan = plan;
        this.config = config;
        this.flows = flows;
        this.level = level;
        this.vents = vents;
    }

    /** An empty plan: no lava anywhere. */
    public static LavaPlan none(DrainagePlan plan, LavaConfig config) {
        int[] level = new int[plan.grid().cells()];
        Arrays.fill(level, DrainagePlan.DRY);
        return new LavaPlan(plan, config, List.of(), level, 0);
    }

    /**
     * @param ventBiome true for a cell whose ground lies in a vent biome (asked only of summits high enough)
     */
    public static LavaPlan solve(DrainagePlan plan, IntPredicate ventBiome, LavaConfig c, long seed) {
        DrainageGrid g = plan.grid();
        if (!c.enabled()) {
            return none(plan, c);
        }
        List<Integer> summits = new ArrayList<>();
        int[] s = g.surface();
        for (int k = 0; k < g.cells(); k++) {
            if (g.sink(k) || plan.wet(k) || plan.sea(k) || s[k] < g.seaLevel() - 1 + c.ventRise() || !summit(g, k)) {
                continue;
            }
            if (ventBiome.test(k)) {
                summits.add(k);
            }
        }
        summits.sort((a, b) -> s[a] != s[b] ? Integer.compare(s[b], s[a]) : Integer.compare(a, b));
        int[] level = new int[g.cells()];
        Arrays.fill(level, DrainagePlan.DRY);
        int[] claim = new int[g.cells()];
        Arrays.fill(claim, -1);
        List<Integer> vents = new ArrayList<>();
        List<Flow> flows = new ArrayList<>();
        for (int v : summits) {
            int i = g.col(v);
            int j = g.row(v);
            if (Seeded.unit(Seeded.hash(seed, i, j, 0x1A70)) >= c.ventChance() || near(g, vents, v, c.ventSpacing())) {
                continue;
            }
            vents.add(v);
            for (int start : flanks(g, plan, v, c, seed)) {
                Flow f = run(plan, v, start, flows.size(), claim, level, c, seed);
                if (f != null) {
                    flows.add(f);
                }
            }
        }
        return new LavaPlan(plan, c, List.copyOf(flows), level, vents.size());
    }

    /** True where a cell stands at least as high as each of its eight neighbours. */
    private static boolean summit(DrainageGrid g, int k) {
        int i = g.col(k);
        int j = g.row(k);
        for (int dj = -1; dj <= 1; dj++) {
            for (int di = -1; di <= 1; di++) {
                if ((di != 0 || dj != 0) && g.inside(i + di, j + dj) && g.surface()[g.index(i + di, j + dj)] > g.surface()[k]) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean near(DrainageGrid g, List<Integer> vents, int k, int spacing) {
        for (int v : vents) {
            if (Math.max(Math.abs(g.col(v) - g.col(k)), Math.abs(g.row(v) - g.row(k))) <= spacing) {
                return true;
            }
        }
        return false;
    }

    private static final int[] RING_I = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] RING_J = {0, 1, 1, 1, 0, -1, -1, -1};

    /**
     * The cells a vent's flows start in: its lower, dry neighbours, steepest drop first, each at least two of the eight
     * headings from those taken; the first always, the rest by the seed.
     */
    private static List<Integer> flanks(DrainageGrid g, DrainagePlan plan, int v, LavaConfig c, long seed) {
        Integer[] order = {0, 1, 2, 3, 4, 5, 6, 7};
        int[] drop = new int[8];
        for (int d = 0; d < 8; d++) {
            int ni = g.col(v) + RING_I[d];
            int nj = g.row(v) + RING_J[d];
            drop[d] = !g.inside(ni, nj) || plan.wet(g.index(ni, nj)) ? Integer.MIN_VALUE
                    : g.surface()[v] - g.surface()[g.index(ni, nj)];
        }
        Arrays.sort(order, (a, b) -> drop[a] != drop[b] ? Integer.compare(drop[b], drop[a]) : Integer.compare(a, b));
        List<Integer> out = new ArrayList<>();
        List<Integer> taken = new ArrayList<>();
        for (int d : order) {
            if (out.size() >= c.flows() || drop[d] <= 0) {
                break;
            }
            boolean apart = taken.stream().allMatch(t -> Math.min(Math.floorMod(t - d, 8), Math.floorMod(d - t, 8)) >= 2);
            boolean chosen = out.isEmpty() || Seeded.unit(Seeded.hash(seed, g.col(v), g.row(v), 0x1A71 + d)) < 0.6;
            if (apart && chosen) {
                taken.add(d);
                out.add(g.index(g.col(v) + RING_I[d], g.row(v) + RING_J[d]));
            }
        }
        return out;
    }

    /** Runs one flow from its vent through start down the plan's way to the sea; null if start is already lava. */
    private static Flow run(DrainagePlan plan, int vent, int start, int id, int[] claim, int[] level, LavaConfig c, long seed) {
        DrainageGrid g = plan.grid();
        if (claim[start] >= 0) {
            return null;
        }
        int length = c.minCells() + (int) (Seeded.unit(Seeded.hash(seed, g.col(start), g.row(start), 0x1A72))
                * (Math.max(c.minCells(), c.maxCells()) - c.minCells() + 1));
        List<Integer> cells = new ArrayList<>();
        List<Integer> tops = new ArrayList<>();
        int top = level[vent] != DrainagePlan.DRY ? level[vent] : g.top(vent);
        cells.add(vent);
        tops.add(top);
        if (claim[vent] < 0) {
            claim[vent] = id;
            level[vent] = top;
        }
        End end = End.COOLED;
        int next = -1;
        for (int cell = start; ; ) {
            top = Math.min(top, g.top(cell));
            cells.add(cell);
            tops.add(top);
            claim[cell] = id;
            level[cell] = top;
            int p = plan.parent(cell);
            if (p < 0) {
                break;
            }
            if (plan.sea(p) || plan.wet(p)) {
                end = End.QUENCHED;
                next = p;
                break;
            }
            if (claim[p] >= 0) {
                if (claim[p] != id && level[p] <= top) {
                    end = End.JOINED;
                }
                next = claim[p] != id && p != vent ? p : -1;
                break;
            }
            if (cells.size() > length || g.top(p) > top + 1) {
                next = g.top(p) > top + 1 ? -1 : p;
                break;
            }
            cell = p;
        }
        return new Flow(id, cells.stream().mapToInt(Integer::intValue).toArray(),
                tops.stream().mapToInt(Integer::intValue).toArray(), end, next);
    }

    public DrainagePlan drainage() {
        return plan;
    }

    public LavaConfig config() {
        return config;
    }

    public List<Flow> flows() {
        return flows;
    }

    /** The lava top in a cell a flow runs through, or {@link DrainagePlan#DRY}. */
    public int level(int cell) {
        return level[cell];
    }

    /** How many vents hold flows. */
    public int vents() {
        return vents;
    }
}
