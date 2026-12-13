package com.cybersicilian.exile_frontier.boss.wither;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The soul-fire grate that closes a gate of the Tithe Court while the Wither is fought (docs/bosses/10-wither.md §
 * Summon and arena). The fight sets it and takes it away. You can walk through one, at a cost the fight charges (4% and
 * you are out of the fight); in Hollow it is {@link #SOLID} until the fight ends.
 */
public class TitheGrateBlock extends Block {
    public static final BooleanProperty SOLID = BooleanProperty.create("solid");

    public TitheGrateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SOLID, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SOLID);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SOLID) ? Shapes.block() : Shapes.empty();
    }
}
