package com.cybersicilian.exile_core.client.perf;

import net.minecraft.world.phys.shapes.*;

/** One traversal per join. All state belongs to this invocation, including when a mod calls join recursively. */
public final class GridJoin {
    // IndexMerger is package-private at compile time. Its public callback is inherited by IdenticalMerger.
    public interface Axis {
        int size();
        boolean forMergedIndexes(IdenticalMerger.IndexConsumer consumer);
    }

    public interface Output {
        void exile$setCell(int x, int y, int z);
        void exile$setBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ);
    }

    public static boolean supported(Object axis) {
        if (!(axis instanceof Axis)) return false;
        var c = axis.getClass();
        return c == IdenticalMerger.class || c == DiscreteCubeMerger.class || c == IndirectMerger.class
                || c == NonOverlappingMerger.class
                || c.getName().equals("net.caffeinemc.mods.lithium.common.shapes.pairs.LithiumDoublePairList");
    }

    private final DiscreteVoxelShape a, b;
    private final Axis yAxis, zAxis;
    private final BooleanOp op;
    private final Output output;
    private final IdenticalMerger.IndexConsumer row = this::row, cell = this::cell;
    private int ax, bx, x, ay, by, y;
    private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
    private boolean found;

    private GridJoin(DiscreteVoxelShape a, DiscreteVoxelShape b, Axis y, Axis z, BooleanOp op, Output out) {
        this.a = a;
        this.b = b;
        this.yAxis = y;
        this.zAxis = z;
        this.op = op;
        this.output = out;
    }

    public static BitSetDiscreteVoxelShape join(DiscreteVoxelShape a, DiscreteVoxelShape b, Axis x, Axis y, Axis z,
                                                BooleanOp op) {
        int sx = x.size() - 1, sy = y.size() - 1, sz = z.size() - 1;
        var result = new BitSetDiscreteVoxelShape(sx, sy, sz);
        var out = (Output) (Object) result;
        // With one identical interval on each axis there is just the pair (0,0).
        // Avoid a traversal object for this common single-cell case.
        if (sx == 1 && sy == 1 && sz == 1 && x instanceof IdenticalMerger
                && y instanceof IdenticalMerger && z instanceof IdenticalMerger) {
            if (op.apply(a.isFullWide(0, 0, 0), b.isFullWide(0, 0, 0))) result.fill(0, 0, 0);
            else out.exile$setBounds(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                    Integer.MIN_VALUE + 1, Integer.MIN_VALUE + 1, Integer.MIN_VALUE + 1);
            return result;
        }
        var join = new GridJoin(a, b, y, z, op, out);
        x.forMergedIndexes(join::slice);
        // Preserve even the original empty shape's extreme bounds.
        out.exile$setBounds(join.minX, join.minY, join.minZ, join.maxX + 1, join.maxY + 1, join.maxZ + 1);
        return result;
    }

    private boolean slice(int aIndex, int bIndex, int index) {
        ax = aIndex;
        bx = bIndex;
        x = index;
        found = false;
        yAxis.forMergedIndexes(row);
        if (found) {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
        }
        return true;
    }

    private boolean row(int aIndex, int bIndex, int index) {
        ay = aIndex;
        by = bIndex;
        y = index;
        boolean earlier = found;
        found = false;
        zAxis.forMergedIndexes(cell);
        if (found) {
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        found |= earlier;
        return true;
    }

    private boolean cell(int az, int bz, int z) {
        if (op.apply(a.isFullWide(ax, ay, az), b.isFullWide(bx, by, bz))) {
            output.exile$setCell(x, y, z);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
            found = true;
        }
        return true;
    }
}
