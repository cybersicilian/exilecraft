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
 * Gorse ({@code exile_wilderness:gorse}, #3266): the Gorse Common's waist-high spiny shrub with yellow blossoms.
 * Brushing against it does no harm (vanilla-plus, no damage). Cut with shears or an axe it yields gorse sprigs,
 * which bind into fast-burning gorse faggots and crush to yellow dye.
 */
public final class GorseBlock extends BushBlock {
    public static final MapCodec<GorseBlock> CODEC = simpleCodec(GorseBlock::new);
    private static final VoxelShape SHAPE = box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

    public GorseBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<GorseBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}
