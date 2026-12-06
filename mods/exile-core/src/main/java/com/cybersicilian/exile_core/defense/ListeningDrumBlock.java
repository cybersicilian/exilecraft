package com.cybersicilian.exile_core.defense;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The listening drum (docs/invasions-and-defense.md, the answers to the raider roles; #1907), made from the Undermining's
 * rumble sacs: a squat drum with dried peas on its hide. When a sapper digs within {@code Listening.RANGE} blocks the
 * skin shivers, the peas jump, it sounds, and its brass needle swings to point at the digging; while it hears, it gives a
 * redstone signal, stronger the nearer the dig, so a wire can ring the alarm. It faces nowhere: the needle points by the
 * world's north.
 */
public final class ListeningDrumBlock extends BaseEntityBlock {
    public static final MapCodec<ListeningDrumBlock> CODEC = simpleCodec(ListeningDrumBlock::new);
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 11, 15);

    public ListeningDrumBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ListeningDrumBlockEntity(pos, state); }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof ListeningDrumBlockEntity drum ? drum.power() : 0;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ListeningDrumBlockEntity drum) drum.quiet(level);
    }
}
