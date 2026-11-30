package com.cybersicilian.exile_core.garbage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A heap lying on the ground: garbage (in {@code #c:garbage}, so rats and the home score both see it) or tailings
 * (in {@code #exile_core:tailings}, the hook for the soil system). Passable, so a heap never traps anyone.
 */
public final class HeapBlock extends Block {
    public static final MapCodec<HeapBlock> CODEC = simpleCodec(HeapBlock::new);
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 5, 15);

    public HeapBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }
}
