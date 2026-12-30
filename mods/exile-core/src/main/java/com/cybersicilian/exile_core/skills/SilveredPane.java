package com.cybersicilian.exile_core.skills;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Place from indoors. The opaque quad faces away from the builder and has no inward back face. */
final class SilveredPane extends HorizontalDirectionalBlock {
    private static final MapCodec<SilveredPane> CODEC=simpleCodec(SilveredPane::new);
    private static final VoxelShape X=Block.box(7,0,0,9,16,16);
    private static final VoxelShape Z=Block.box(0,0,7,16,16,9);

    SilveredPane(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }
    @Override protected MapCodec<SilveredPane> codec() {return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection());
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return state.getValue(FACING).getAxis()==Direction.Axis.X?X:Z;
    }
}
