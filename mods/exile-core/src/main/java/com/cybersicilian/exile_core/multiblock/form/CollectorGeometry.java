package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Pure geometry for a collector: a gate touches its exterior table and its
 * dedicated output is directly below the gate. Coordinates are world coordinates;
 * callers supply the table belonging to the already-rotated formed layout.
 * This class does not authorize inventory access or load chunks. */
final class CollectorGeometry {
    private CollectorGeometry() {}

    record Station(BlockPos table, BlockPos gate, BlockPos output) {}

    /** Only the exposed edge, even if another gate is nearer. */
    static Station exterior(BlockPos table,Direction outward) {
        var gate=table.relative(outward);
        return new Station(table,gate,gate.below());
    }
}
