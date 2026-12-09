package com.cybersicilian.exile_wilderness.world.drainage;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Open water that the sky reaches: a stream, a lake, a pond, at any height. The drainage plan lays its streams and
 * lakes in land biomes and often above sea level, where vanilla's fish rules (sea level and the 13 blocks under it,
 * plain water overhead) never let a fish spawn. {@link WaterLife} and the fish-spawn mixin ask this instead; a pool in a
 * cave stays empty because no sky light reaches the air over it. The Tide fork has its own copy (FORK.md, change 16),
 * since Tide cannot depend on this mod.
 */
public final class SurfaceWater {
    /** How deep water may stand over a surface-water fish. */
    public static final int DEPTH = 16;

    private SurfaceWater() {
    }

    /** The water over pos rises at most {@link #DEPTH} blocks to air that the sky lights. */
    public static boolean at(LevelAccessor level, BlockPos pos) {
        BlockPos.MutableBlockPos p = pos.mutable();
        for (int i = 0; i < DEPTH && level.getFluidState(p).is(FluidTags.WATER); i++) {
            p.move(0, 1, 0);
        }
        return level.getBlockState(p).isAir() && level.getBrightness(LightLayer.SKY, p) > 0;
    }

    /** A water block a fish may swim under: plain water or running stream water, not a waterlogged block. */
    public static boolean waterBlock(BlockState state) {
        return state.getBlock() instanceof LiquidBlock && state.getFluidState().is(FluidTags.WATER);
    }

    /**
     * Room for a surface-water fish at pos: water under it and a water block over it, and either vanilla's band (sea
     * level and the 13 blocks under it) or surface water above sea level.
     */
    public static boolean fishRoom(LevelAccessor level, BlockPos pos) {
        if (!level.getFluidState(pos.below()).is(FluidTags.WATER) || !waterBlock(level.getBlockState(pos.above()))) {
            return false;
        }
        int sea = level.getSeaLevel();
        return pos.getY() <= sea ? pos.getY() >= sea - 13 : at(level, pos);
    }
}
