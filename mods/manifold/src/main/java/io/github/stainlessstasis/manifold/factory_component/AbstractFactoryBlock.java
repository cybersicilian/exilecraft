package io.github.stainlessstasis.manifold.factory_component;

import io.github.stainlessstasis.manifold.factory.FactoryLinking;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.multiblock.Multiblock;
import io.github.stainlessstasis.manifold.util.DirectionalOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractFactoryBlock extends BaseEntityBlock {
    protected AbstractFactoryBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onPlace(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock()) && level instanceof ServerLevel serverLevel) {
            FactoryLinking.relinkSelfAndNeighbors(serverLevel, pos);
        }
    }

    @Override
    public void setPlacedBy(
            @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack
    ) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;

        if (this instanceof Multiblock<?> multiblock) {
            multiblock.stampMultiblockFillers(level, pos, DirectionalOffset.facingOf(state));
        }
    }

    @Override
    protected void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Block block, @NotNull BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, fromPos, movedByPiston);
        if (level instanceof ServerLevel serverLevel) {
            notifyNeighborChanged(level.getBlockEntity(pos), serverLevel);
        }
    }

    protected abstract void notifyNeighborChanged(BlockEntity blockEntity, ServerLevel level);

    // 1.21.1 port: 26.1 calls affectNeighborsAfterRemoval itself; here onRemove calls it, guarded so a state change is not a removal.
    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level anyLevel, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        super.onRemove(state, anyLevel, pos, newState, movedByPiston);
        if (state.is(newState.getBlock()) || !(anyLevel instanceof ServerLevel level)) return;
        affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {

        if (this instanceof Multiblock<?> multiblock) {
            multiblock.demolishMultiblockFillers(level, pos, DirectionalOffset.facingOf(state));
        }

        FactoryNetwork.get(level).getPowerGrid().removeNode(GlobalPos.of(level.dimension(), pos));
    }
}