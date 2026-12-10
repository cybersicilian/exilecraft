package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The lava plan drawn at block scale, the same way {@link Channel} draws water: each flow runs node to node through
 * its cells as {@link Reach}es fitted to the ground (through the low ground, winding less than water, its top stepping
 * down with the land), from a narrow vent to a wider front. Its front is a second set of reaches, painted apart as
 * crust: a tongue of cooled rock running on toward the water that quenched it, or a lobe where it cooled.
 *
 * <p>Flows are few, so each keeps a rough box and is fitted only when a painted box first touches it. Every column's
 * answer depends only on the plans, the seed and the land, so neighbouring chunks agree. Pure: no Minecraft types.
 */
public final class LavaChannel {
    /** How far over its cell's top a vent's lava may stand where the summit's ground is higher. */
    private static final int VENT_RISE = 8;
    /** How far a cooled front's lobe runs on past its last node when there is no cell ahead to aim at, in blocks. */
    private static final double LOBE = 12;

    private final LavaPlan plan;
    private final Channel water;
    private final DrainageGrid grid;
    private final long seed;
    private final TerrainLattice land;
    private final int[][] boxes;
    private final ConcurrentHashMap<Integer, Reach[][]> fitted = new ConcurrentHashMap<>();

    /** What the lava asks of a box: the lava's columns (level, depth, heading, and off: blocks from the lava's edge) and the crust's. */
    public record Painted(Channel.Columns lava, Channel.Columns crust) {
    }

    public LavaChannel(LavaPlan plan, Channel water, Ground ground, long seed) {
        this.plan = plan;
        this.water = water;
        this.grid = plan.drainage().grid();
        this.seed = seed;
        this.land = new TerrainLattice(ground);
        double pad = grid.cell() + Reach.MAX_MARGIN + Reach.MEANDER + plan.config().maxHalf() * Reach.WIDEST * 1.5 + LOBE + Reach.BANK;
        List<LavaPlan.Flow> flows = plan.flows();
        boxes = new int[flows.size()][];
        for (int f = 0; f < flows.size(); f++) {
            double x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
            LavaPlan.Flow flow = flows.get(f);
            for (int cell : flow.cells()) {
                x0 = Math.min(x0, grid.centre(grid.col(cell)));
                x1 = Math.max(x1, grid.centre(grid.col(cell)));
                z0 = Math.min(z0, grid.centre(grid.row(cell)));
                z1 = Math.max(z1, grid.centre(grid.row(cell)));
            }
            boxes[f] = new int[] {(int) Math.floor(x0 - pad), (int) Math.floor(z0 - pad), (int) Math.ceil(x1 + pad), (int) Math.ceil(z1 + pad)};
        }
    }

    public LavaPlan plan() {
        return plan;
    }

    /** The lava and crust over a box, or null when no flow comes near it. */
    public Painted paint(int x0, int z0, int w, int h) {
        Channel.Columns lava = null;
        Channel.Columns crust = null;
        for (int f = 0; f < boxes.length; f++) {
            int[] b = boxes[f];
            if (b[2] < x0 || b[3] < z0 || b[0] >= x0 + w || b[1] >= z0 + h) {
                continue;
            }
            if (lava == null) {
                lava = new Channel.Columns(x0, z0, w, h);
                crust = new Channel.Columns(x0, z0, w, h);
            }
            Reach[][] r = reaches(f);
            for (Reach reach : r[0]) {
                reach.stamp(lava);
            }
            for (Reach reach : r[1]) {
                reach.stamp(crust);
            }
        }
        if (lava == null) {
            return null;
        }
        lava.shapeBanks();
        return new Painted(lava, crust);
    }

    private Reach[][] reaches(int f) {
        Reach[][] r = fitted.get(f);
        if (r == null) {
            r = fit(plan.flows().get(f));
            Reach[][] had = fitted.putIfAbsent(f, r);
            r = had != null ? had : r;
        }
        return r;
    }

    /**
     * Fits a flow: a reach from each cell's node to the next's, its top at each node the ground's there held between
     * the cell's planned top and the node before (so it never rises), the vent's up to {@link #VENT_RISE} over its
     * cell; a joining flow runs on to the node of the cell it joins. Then the front: from the last node toward the
     * cell it ended at (most of the way to water that quenched it, half way otherwise) or straight on, as crust.
     */
    private Reach[][] fit(LavaPlan.Flow flow) {
        LavaConfig c = plan.config();
        int[] cells = flow.cells();
        int n = cells.length;
        int[] at = new int[n];
        double[][] nodes = new double[n][];
        for (int i = 0; i < n; i++) {
            nodes[i] = water.node(cells[i]);
            int ground = (int) Math.round(land.height(nodes[i][0], nodes[i][1]));
            int lo = flow.levels()[i];
            int hi = i == 0 ? lo + VENT_RISE : at[i - 1];
            at[i] = Math.max(lo, Math.min(hi, ground));
            if (i > 0) {
                at[i] = Math.min(at[i], at[i - 1]);
            }
        }
        boolean joins = flow.end() == LavaPlan.End.JOINED;
        Reach[] lava = new Reach[n - 1 + (joins ? 1 : 0)];
        for (int i = 0; i < n - 1; i++) {
            lava[i] = Reach.fit(nodes[i], nodes[i + 1], at[i], at[i + 1], c.halfWidth(i), c.halfWidth(i + 1), c.wind(),
                    Seeded.hash(seed, flow.id(), i, 0x1A7B), cells[i], land);
        }
        if (joins) {
            int end = Math.min(at[n - 1], plan.level(flow.next()));
            lava[n - 1] = Reach.fit(nodes[n - 1], water.node(flow.next()), at[n - 1], end, c.halfWidth(n - 1),
                    c.halfWidth(n), c.wind(), Seeded.hash(seed, flow.id(), n - 1, 0x1A7B), cells[n - 1], land);
            return new Reach[][] {lava, new Reach[0]};
        }
        double[] from = nodes[n - 1];
        double[] to;
        if (flow.next() >= 0) {
            double[] ahead = water.node(flow.next());
            double share = flow.end() == LavaPlan.End.QUENCHED ? 0.8 : 0.5;
            to = new double[] {from[0] + (ahead[0] - from[0]) * share, from[1] + (ahead[1] - from[1]) * share};
        } else {
            double[] back = nodes[Math.max(0, n - 2)];
            double dx = from[0] - back[0];
            double dz = from[1] - back[1];
            double len = Math.max(1e-6, Math.hypot(dx, dz));
            to = new double[] {from[0] + dx / len * LOBE, from[1] + dz / len * LOBE};
        }
        int floor = grid.seaLevel() - 1;
        int end = Math.max(floor, Math.min(at[n - 1], (int) Math.round(land.height(to[0], to[1]))));
        double lobe = c.halfWidth(n) * 1.4;
        Reach front = Reach.fit(from, to, at[n - 1], end, lobe, lobe, c.wind(), Seeded.hash(seed, flow.id(), n, 0x1A7C),
                cells[n - 1], land);
        return new Reach[][] {lava, new Reach[] {front}};
    }
}
