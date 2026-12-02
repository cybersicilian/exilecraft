package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.RiverHeading;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sets a chunk's river-biome rivers running: the top of their sea-level water becomes running water (StreamWaterBlock)
 * turned the way the land drains, bent along the river's own channel (RiverHeading). Only the top {@link #DEPTH} blocks:
 * vanilla's fish and squid spawn only under plain water, and what swims deeper is pushed by {@link Currents}.
 */
final class Rivers {
    /** Deep enough for a boat, a swimmer and what floats. */
    private static final int DEPTH = 2;

    private Rivers() {
    }

    static int chunk(WorldGenLevel level, ChunkPos chunk, Channel channel, Channel.Columns cols) {
        int top = level.getSeaLevel() - 1;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos ahead = new BlockPos.MutableBlockPos();
        RiverHeading.Water water = (x, z) -> level.getFluidState(ahead.set(x, top, z)).is(FluidTags.WATER);
        int laid = 0;
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                if (cols.lake[cols.index(x, z)] != DrainagePlan.DRY || !level.getBlockState(m.set(x, top, z)).is(Blocks.WATER)
                        || !level.getBiome(m).is(BiomeTags.IS_RIVER)) {
                    continue;
                }
                double[] drift = channel.drift(x, z);
                byte heading = RiverHeading.of(water, x, z, drift[0], drift[1]);
                if (heading < 0) {
                    continue;
                }
                BlockState running = WildBlocks.STREAM_WATER.get().defaultBlockState()
                        .setValue(StreamWaterBlock.FLOW, (int) heading);
                for (int y = top; y > top - DEPTH; y--) {
                    BlockState s = level.getBlockState(m.set(x, y, z));
                    if (s.is(Blocks.WATER) && s.getFluidState().isSource()) {
                        level.setBlock(m, running, 2);
                        laid++;
                    }
                }
            }
        }
        return laid;
    }
}
