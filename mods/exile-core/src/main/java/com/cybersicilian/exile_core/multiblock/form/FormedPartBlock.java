package com.cybersicilian.exile_core.multiblock.form;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Every cell of a formed machine but the controller (#2298): invisible (the master draws the machine), full collision,
 * no drops of its own. Its block entity keeps the block it was and where the master stands.
 */
public final class FormedPartBlock extends FormedBlock {
    public static final MapCodec<FormedPartBlock> CODEC = simpleCodec(FormedPartBlock::new);

    public FormedPartBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FormedPartBlockEntity(pos, state); }
}
