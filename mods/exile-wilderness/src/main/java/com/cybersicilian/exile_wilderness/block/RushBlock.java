package com.cybersicilian.exile_wilderness.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Rush: a clump of tall stems that grows by water in the Sedgemere. Not replaceable like grass, because it is a crop
 * you cut: it drops rush, which twists into cordage and lays as thatch. It roots in wet ground as well as soil.
 */
public final class RushBlock extends BushBlock {
    public static final MapCodec<RushBlock> CODEC = simpleCodec(RushBlock::new);
    private static final VoxelShape SHAPE = box(3.0, 0.0, 3.0, 13.0, 14.0, 13.0);

    public RushBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<RushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.MUD) || state.is(Blocks.CLAY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}
