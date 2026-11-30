package com.cybersicilian.exile_frontier.foundry;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Keeper's Crucible set down (#930): the Foundry Keeper's own pot, still holding its melt. Built into a Tinkers
 * smeltery's wall or set against it (or beside an alloyer), it is what lets the smeltery alloy; Exile Tinkers reads it
 * by the block tag {@code #exile_tinkers:alloy_crucibles}. Shaped like a cauldron: a thick rim on four feet.
 */
public final class KeepersCrucibleBlock extends Block {
    public static final MapCodec<KeepersCrucibleBlock> CODEC = simpleCodec(KeepersCrucibleBlock::new);
    private static final VoxelShape SHAPE = Shapes.join(Shapes.block(), Shapes.or(box(0, 0, 4, 16, 3, 12),
            box(4, 0, 0, 12, 3, 16), box(2, 0, 2, 14, 3, 14), box(2, 4, 2, 14, 16, 14)), BooleanOp.ONLY_FIRST);

    public KeepersCrucibleBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }
}
