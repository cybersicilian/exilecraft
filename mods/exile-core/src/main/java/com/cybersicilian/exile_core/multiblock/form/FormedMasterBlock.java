package com.cybersicilian.exile_core.multiblock.form;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The formed machine's one block entity, at the controller cell (#2298). {@link #TICKING} is set as it forms from the
 * behaviour's {@link FormedBehaviour#ticks()}, so a machine that waits for hands never gets a ticker at all.
 */
public final class FormedMasterBlock extends FormedBlock {
    public static final MapCodec<FormedMasterBlock> CODEC = simpleCodec(FormedMasterBlock::new);
    public static final BooleanProperty TICKING = BooleanProperty.create("ticking");

    public FormedMasterBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(TICKING, false).setValue(CLEAR, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TICKING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FormedMasterBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || !state.getValue(TICKING)) return null;
        return createTickerHelper(type, FormRegistry.MASTER_BE.get(), (l, p, s, be) -> be.serverTick());
    }
}
