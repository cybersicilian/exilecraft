package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Clearance for the launch platform's optional Exile observation bay only.
 * This is not a launch, crane, rocket, or native structure safety check.
 * Root and facing must already have been authenticated against the selected layout. */
public final class LaunchClearance {
    private LaunchClearance() {}

    /** Checks the cell above the authored bay and the adjacent outward approach.
     * Never requests a chunk and never changes the world. */
    public static boolean supports(ServerLevel level, BlockPos root, Direction facing) {
        if (level == null || root == null || facing == null || !facing.getAxis().isHorizontal()) return false;
        // The north-facing plan has its bay at (-5,-1,0), facing west.
        // InterfacePlan.Offset.turn rotates (x,z) to (-z,x) for each clockwise turn.
        Direction outward = switch (facing) {
            case NORTH -> Direction.WEST;
            case EAST -> Direction.NORTH;
            case SOUTH -> Direction.EAST;
            case WEST -> Direction.SOUTH;
            default -> throw new IllegalStateException("Horizontal facing required");
        };
        BlockPos bay = root.relative(outward, 5);
        return clear(level, bay) && clear(level, bay.relative(outward));
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
