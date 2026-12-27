package com.cybersicilian.exile_wilderness.entity.drift;

import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import com.cybersicilian.exile_wilderness.world.sea.SeaDeeps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;

/** Loaded water clearance for a Drift house. Never asks the chunk source to load a chunk. */
public final class DriftWater {
    private DriftWater() {}

    public static boolean clear(ServerLevel level, int x, int y, int z) {
        if (!Fathom.is(level) || !SeaDeeps.fathomOpen()
                || x <= Integer.MIN_VALUE + DriftPlacement.HALF_WIDTH
                || x >= Integer.MAX_VALUE - DriftPlacement.HALF_WIDTH
                || z <= Integer.MIN_VALUE + DriftPlacement.HALF_WIDTH
                || z >= Integer.MAX_VALUE - DriftPlacement.HALF_WIDTH) return false;
        return DriftPlacement.canPlace(x, y, z, SeaDeeps.fathomFloor(x, z), SeaDeeps.share(x, z),
                (minX, minY, minZ, maxX, maxY, maxZ) -> {
                    if (minY < level.getMinBuildHeight() || maxY >= level.getMaxBuildHeight()) return false;
                    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                    for (int bx = minX; bx <= maxX; bx++) {
                        for (int bz = minZ; bz <= maxZ; bz++) {
                            pos.set(bx, minY, bz);
                            if (!level.hasChunkAt(pos) || SeaDeeps.share(bx, bz) < 0.5
                                    || !Double.isFinite(SeaDeeps.fathomFloor(bx, bz))
                                    || minY <= SeaDeeps.fathomFloor(bx, bz) + DriftPlacement.FLOOR_CLEARANCE) return false;
                            for (int by = minY; by <= maxY; by++) {
                                pos.set(bx, by, bz);
                                BlockState state = level.getBlockState(pos);
                                if (!state.getFluidState().is(FluidTags.WATER)
                                        || !state.getCollisionShape(level, pos).isEmpty()) return false;
                            }
                        }
                    }
                    return true;
                });
    }

    private static boolean representable(DriftRoute.Point p) {
        // Leave room for the house bounds and the inclusive loop increments.
        return p.x() > Integer.MIN_VALUE + 8.0 && p.x() < Integer.MAX_VALUE - 8.0
                && p.y() > Integer.MIN_VALUE + 8.0 && p.y() < Integer.MAX_VALUE - 8.0
                && p.z() > Integer.MIN_VALUE + 8.0 && p.z() < Integer.MAX_VALUE - 8.0;
    }

    /** A route step is at most a tenth of a block, so testing both enclosing integer volumes covers its sweep. */
    public static boolean swept(ServerLevel level, DriftRoute.Point from, DriftRoute.Point to) {
        if (from == null || to == null || !from.finite() || !to.finite()
                || from.distance(to) > DriftRoute.MAX_STEP + 1.0e-9
                || !representable(from) || !representable(to)) return false;
        int minX = (int) Math.floor(Math.min(from.x(), to.x()));
        int maxX = (int) Math.floor(Math.max(from.x(), to.x()));
        int minY = (int) Math.floor(Math.min(from.y(), to.y()));
        int maxY = (int) Math.floor(Math.max(from.y(), to.y()));
        int minZ = (int) Math.floor(Math.min(from.z(), to.z()));
        int maxZ = (int) Math.floor(Math.max(from.z(), to.z()));
        for (int x = minX; x <= maxX; x++)
            for (int y = minY; y <= maxY; y++)
                for (int z = minZ; z <= maxZ; z++)
                    if (!clear(level, x, y, z)) return false;
        return true;
    }
}
