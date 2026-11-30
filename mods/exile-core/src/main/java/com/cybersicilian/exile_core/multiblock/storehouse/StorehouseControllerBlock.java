package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The storehouse's controller: set into the wall of a storehouse built to {@code data/exile_core/exile/multiblocks/storehouse.json}. */
public final class StorehouseControllerBlock extends MultiblockControllerBlock {
    public static final MapCodec<StorehouseControllerBlock> CODEC = simpleCodec(StorehouseControllerBlock::new);

    public StorehouseControllerBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected BlockEntityType<? extends MultiblockControllerBlockEntity> controllerType() { return StorehouseRegistry.CONTROLLER_BE.get(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StorehouseControllerBlockEntity(pos, state); }
}
