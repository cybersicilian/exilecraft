package com.cybersicilian.exile_wilderness.entity.sea;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelReader;

/** Spring-tide timing and the water's edge used by horseshoe crabs. */
final class HorseshoeShore {
    private HorseshoeShore() {}

    static boolean spawningNight(boolean night, int moonPhase) {
        return night && (moonPhase == 0 || moonPhase == 4);
    }

    /** Exposed sand at the edge of shallow water, not a random inland heightmap position. */
    static boolean isBeach(LevelReader level, BlockPos pos) {
        if (!level.getBlockState(pos.below()).is(BlockTags.SAND)
                || !level.getBlockState(pos).isAir()) return false;
        for (BlockPos adjacent : new BlockPos[] {pos.north(), pos.south(), pos.east(), pos.west()}) {
            if (level.getFluidState(adjacent).is(FluidTags.WATER)
                    || level.getFluidState(adjacent.below()).is(FluidTags.WATER)) return true;
        }
        return false;
    }
}
