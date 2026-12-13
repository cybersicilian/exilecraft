package com.cybersicilian.exile_legends.thanok;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The iron post a gang of Thanok's collared hands is chained to in its cell (#2267). Break it and the gang is
 * unchained ({@link ThanokRising#onBreak}): that is the place's verb.
 */
public class ShacklePostBlock extends Block {
    private static final VoxelShape POST = Block.box(6, 0, 6, 10, 16, 10);

    public ShacklePostBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POST;
    }
}
