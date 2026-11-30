package io.github.stainlessstasis.manifold.port.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.21.1 port (FORK.md): the fields of 26.1's {@code BlockEntityRenderState} that Manifold reads. A 1.21.1 renderer
 * fills one in its render call (see MultiblockRenderer) instead of in a separate extract pass.
 */
public class BlockEntityRenderState {
    public BlockPos blockPos = BlockPos.ZERO;
    public BlockState blockState = Blocks.AIR.defaultBlockState();
    public int lightCoords;

    public static void extractBase(BlockEntity blockEntity, BlockEntityRenderState state, int lightCoords) {
        state.blockPos = blockEntity.getBlockPos();
        state.blockState = blockEntity.getBlockState();
        state.lightCoords = lightCoords;
    }
}
