package com.cybersicilian.exile_core.client.perf;

import net.minecraft.world.phys.shapes.*;

/** Batch one exact quarter turn. No retained input or output cache. */
public final class QuarterTurn {
    private QuarterTurn() {}

    public static VoxelShape tryTurn(VoxelShape source) {
        if (source.getClass() != ArrayVoxelShape.class) return null;
        var check = new Planes();
        source.forAllBoxes(check);
        if (!check.safe || check.count < 4) return null;
        var result = new Union();
        source.forAllBoxes(result);
        return result.value.optimize();
    }

    // Check the rotated coordinates before combining. Fall back near merge
    // tolerances or grid snapping thresholds. Keep the intermediate grid bounded.
    private static final class Planes implements Shapes.DoubleLineConsumer {
        private boolean safe = true;
        private int count;
        private final double[][] planes = new double[3][64];
        private final int[] used = new int[3];

        private boolean accept(int axis, double value) {
            if (!(value >= -4 && value <= 4) || Double.doubleToRawLongBits(value) == Long.MIN_VALUE)
                return false;
            // Shapes.create may add grid planes at multiples of 1/8.
            double nearest = Math.rint(value * 8) / 8;
            if (value != nearest && Math.abs(value - nearest) < 1.0e-6) return false;
            var seen = planes[axis];
            int limit = used[axis];
            for (int i = 0; i < limit; i++) {
                if (seen[i] == value) return true;
                if (Math.abs(seen[i] - value) < 1.0e-6) return false;
            }
            if (limit == seen.length) return false;
            seen[used[axis]++] = value;
            return true;
        }

        public void consume(double x, double y, double z, double x1, double y1, double z1) {
            safe = safe && ++count <= 512 && accept(0, 1 - z1) && accept(1, y) && accept(2, x)
                    && accept(0, 1 - z) && accept(1, y1) && accept(2, x1);
        }
    }

    private static final class Union implements Shapes.DoubleLineConsumer {
        private VoxelShape value = Shapes.empty();
        public void consume(double x, double y, double z, double x1, double y1, double z1) {
            var box = Shapes.create(1 - z1, y, x, 1 - z, y1, x1);
            value = Shapes.joinUnoptimized(value, box, BooleanOp.OR);
        }
    }
}
