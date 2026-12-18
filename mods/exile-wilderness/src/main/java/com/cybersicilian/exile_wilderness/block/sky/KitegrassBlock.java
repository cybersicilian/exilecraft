package com.cybersicilian.exile_wilderness.block.sky;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Kitegrass (docs/sky-life.md): the Sky Isle's own grass, tall seed-heads that all lean one way. An island sets its
 * kitegrass leaning along its long axis ({@code SkyIslandPiece}, {@code IslandShape.lean}), and the updrafts rise off
 * the two ends of that axis, so a meadow of it points a glider to its lift. Verb: read. Planted by hand it leans the
 * way the planter faces.
 */
public class KitegrassBlock extends IslePlantBlock {
    public static final MapCodec<KitegrassBlock> CODEC = simpleCodec(KitegrassBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public KitegrassBlock(Properties properties) {
        super(properties, 15.0);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
