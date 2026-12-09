package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A burrow's mouth: the unseen, unbreakable layer at the foot of its shaft ({@link Burrows}). Drop onto it and you go
 * through to the burrow on the other side ({@link BurrowCrossing}). It has no shape, so it can't be aimed at, stood on
 * or seen; the shaft reads as a hole going down into the dark.
 */
public final class BurrowBlock extends Block {
    public static final MapCodec<BurrowBlock> CODEC = simpleCodec(BurrowBlock::new);

    public BurrowBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<BurrowBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level instanceof ServerLevel server) {
            BurrowCrossing.enter(server, pos, entity);
        }
    }
}
