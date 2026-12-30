package com.cybersicilian.exile.rules.district;

import java.util.ArrayList;
import java.util.List;

/**
 * An open pit dug over a rectangle (docs/plans/districts.md § 7, #2443), as an ordered list of steps, top down. The pit
 * is dug in benches one block deep; bench {@code b} is the footprint shrunk by {@code b} on every side, so the walls
 * step in as it goes down and every bench's floor is a ledge one cell wide round the next. The outer ring is the rim,
 * left at ground level. A ramp spirals down the ledges: on each ring a stretch of {@link #RAMP} cells running clockwise
 * is dug one block deeper and set with ramp units, dropping from that ring's floor to the next ring's, and the next
 * ring's stretch starts beside the last one's low end. No ramp cell has a dug cell under it.
 *
 * <p>Heights are layers below the ground: the ground's top block is layer 0 and layer {@code n} is {@code n} blocks
 * down. A ring {@code r} cell is dug through layers 0 to {@code r - 1}, so its floor is the block at layer {@code r}.
 * Depth is capped where the rectangle runs out of rings. No Minecraft types.
 */
public final class PitPlan {
    /** A ramp stretch's length: one block down over this many cells (Exile Ramps' unit). */
    public static final int RAMP = 4;
    /** Directions of travel along a ring, clockwise from north-west: east, south, west, north. */
    public enum Facing { EAST, SOUTH, WEST, NORTH }

    /** One step: dig the block at ({@code x}, {@code layer}, {@code z}), or set a ramp unit there facing downhill. */
    public record Step(boolean ramp, int x, int layer, int z, Facing facing, int part) {}

    private PitPlan() {}

    /** The deepest a rectangle {@code w} by {@code l} can be dug, one ring per bench. */
    public static int maxDepth(int w, int l) {
        return Math.max(0, (Math.min(w, l) - 1) / 2);
    }

    /** The ring a cell is on: 0 at the rectangle's edge, one more for each cell in. */
    public static int ring(int x0, int z0, int x1, int z1, int x, int z) {
        return Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
    }

    /** The steps for a pit over (x0, z0)-(x1, z1), {@code depth} benches deep (capped at {@link #maxDepth}). */
    public static List<Step> plan(int x0, int z0, int x1, int z1, int depth) {
        int ax = Math.min(x0, x1), bx = Math.max(x0, x1), az = Math.min(z0, z1), bz = Math.max(z0, z1);
        int d = Math.max(0, Math.min(depth, maxDepth(bx - ax + 1, bz - az + 1)));
        List<List<Step>> ramps = ramps(ax, az, bx, bz, d);
        List<Step> out = new ArrayList<>();
        for (int layer = 0; layer < d; layer++) {
            List<Step> ramp = ramps.get(layer);
            for (int x = ax; x <= bx; x++) {
                for (int z = az; z <= bz; z++) {
                    if (ring(ax, az, bx, bz, x, z) > layer) out.add(new Step(false, x, layer, z, null, 0));
                }
            }
            // This layer's ramp stretch: its ring's floor blocks are dug out, then the ramp units go in their place.
            for (Step r : ramp) out.add(new Step(false, r.x(), r.layer(), r.z(), null, 0));
            out.addAll(ramp);
        }
        return List.copyOf(out);
    }

    /**
     * Start a hand-dug quarry in a narrow working face and widen it as demand continues.
     * These are the same cuts as a pit with no fitted ramps. The first band crosses the short axis
     * from rim to rim, leaving a walkable step at each end of every deeper bench.
     */
    public static List<Step> faces(int x0, int z0, int x1, int z1, int depth) {
        boolean acrossX = Math.abs(x1 - x0) <= Math.abs(z1 - z0);
        return plan(x0, z0, x1, z1, depth).stream()
                .filter(s -> !s.ramp() && ring(Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1),
                        Math.max(z0, z1), s.x(), s.z()) > s.layer())
                .sorted(java.util.Comparator.comparingLong(s -> Math.abs(acrossX
                        ? 2L * s.z() - z0 - z1 : 2L * s.x() - x0 - x1) / 4))
                .toList();
    }

    /** For each ring 0 .. depth - 1, its ramp stretch, set in place of that ring's floor blocks (layer {@code r}). */
    static List<List<Step>> ramps(int ax, int az, int bx, int bz, int depth) {
        List<List<Step>> out = new ArrayList<>();
        int start = 0;
        for (int r = 0; r < depth; r++) {
            List<int[]> ring = perimeter(ax + r, az + r, bx - r, bz - r);
            List<Step> stretch = new ArrayList<>();
            for (int k = 0; k < RAMP; k++) {
                int[] c = ring.get(Math.floorMod(start + k, ring.size()));
                stretch.add(new Step(true, c[0], r, c[1], Facing.values()[c[2]], k));
            }
            out.add(List.copyOf(stretch));
            if (r + 1 < depth) {
                int[] low = ring.get(Math.floorMod(start + RAMP - 1, ring.size()));
                start = nearest(perimeter(ax + r + 1, az + r + 1, bx - r - 1, bz - r - 1), low);
            }
        }
        return out;
    }

    /** A rectangle's edge cells clockwise from its north-west corner, each with its direction of travel (Facing ordinal). */
    static List<int[]> perimeter(int ax, int az, int bx, int bz) {
        List<int[]> p = new ArrayList<>();
        if (ax == bx && az == bz) {
            p.add(new int[] {ax, az, 0});
            return p;
        }
        for (int x = ax; x < bx; x++) p.add(new int[] {x, az, 0});
        for (int z = az; z < bz; z++) p.add(new int[] {bx, z, 1});
        for (int x = bx; x > ax; x--) p.add(new int[] {x, bz, 2});
        for (int z = bz; z > az; z--) p.add(new int[] {ax, z, 3});
        if (p.isEmpty()) p.add(new int[] {ax, az, 0});
        return p;
    }

    /** The index on {@code ring} of the cell nearest {@code to}, ahead of it clockwise on a tie. */
    private static int nearest(List<int[]> ring, int[] to) {
        int best = 0, bestD = Integer.MAX_VALUE;
        for (int i = 0; i < ring.size(); i++) {
            int dd = Math.max(Math.abs(ring.get(i)[0] - to[0]), Math.abs(ring.get(i)[1] - to[1]));
            if (dd < bestD) {
                best = i;
                bestD = dd;
            }
        }
        return best;
    }
}
