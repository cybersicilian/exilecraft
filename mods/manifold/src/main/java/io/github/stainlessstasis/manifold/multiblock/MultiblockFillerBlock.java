package io.github.stainlessstasis.manifold.multiblock;

import com.mojang.serialization.MapCodec;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MultiblockFillerBlock extends BaseEntityBlock {
    public static final MapCodec<MultiblockFillerBlock> CODEC = simpleCodec(MultiblockFillerBlock::new);

    public MultiblockFillerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new MultiblockFillerBlockEntity(ManifoldBlockEntities.MULTIBLOCK_FILLER.get(), pos, state);
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(
            @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
            @NotNull Player player, @NotNull BlockHitResult hitResult
    ) {
        BlockPos controllerPos = controllerPosAt(level, pos);
        if (controllerPos == null) return InteractionResult.PASS;

        BlockState controllerState = level.getBlockState(controllerPos);
        BlockHitResult redirected = new BlockHitResult(
                hitResult.getLocation(), hitResult.getDirection(), controllerPos, hitResult.isInside()
        );
        return controllerState.useWithoutItem(level, player, redirected);
    }

    // 1.21.1 port: onRemove in place of 26.1's affectNeighborsAfterRemoval.
    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level anyLevel, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        super.onRemove(state, anyLevel, pos, newState, movedByPiston);
        if (state.is(newState.getBlock()) || !(anyLevel instanceof ServerLevel level)) return;

        if (MultiblockDemolition.isInProgress(level)) return;
        BlockPos controllerPos = MultiblockFillerRegistry.controllerPosAt(level, pos);
        MultiblockFillerRegistry.unregister(level, pos);
        if (controllerPos != null) {
            MultiblockDemolition.demolishFromFiller(level, pos, controllerPos);
        }
    }

    private @Nullable BlockPos controllerPosAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MultiblockFillerBlockEntity fillerBE
                ? fillerBE.getControllerPos()
                : null;
    }

    @Override
    protected float getShadeBrightness(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 1f;
    }

    @Override
    protected boolean propagatesSkylightDown(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    protected @NotNull VoxelShape getOcclusionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return Shapes.empty();
    }
}