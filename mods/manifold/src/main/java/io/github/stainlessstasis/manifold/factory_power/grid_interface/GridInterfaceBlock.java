package io.github.stainlessstasis.manifold.factory_power.grid_interface;

import com.mojang.serialization.MapCodec;
import io.github.stainlessstasis.manifold.factory_component.AbstractFactoryBlock;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The FE edge: a power-linkable block whose FE store the grid draws on and fills ({@link GridInterfaceBlockEntity}). */
public class GridInterfaceBlock extends AbstractFactoryBlock {
    private static final MapCodec<GridInterfaceBlock> CODEC = simpleCodec(GridInterfaceBlock::new);

    public GridInterfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new GridInterfaceBlockEntity(pos, state);
    }

    @Override
    protected void notifyNeighborChanged(BlockEntity blockEntity, ServerLevel level) {}

    /** The power node goes with the block (super); so do the network's FE store and any foreign record (#1144). */
    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        FactoryNetwork.get(level).getAdapters().removeEdge(GlobalPos.of(level.dimension(), pos));
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state,
                                                                          @NotNull BlockEntityType<T> type) {
        if (level.isClientSide() || type != ManifoldBlockEntities.GRID_INTERFACE.get()) return null;
        return (unused, pos, unusedState, be) -> ((GridInterfaceBlockEntity) be).serverTick();
    }
}
