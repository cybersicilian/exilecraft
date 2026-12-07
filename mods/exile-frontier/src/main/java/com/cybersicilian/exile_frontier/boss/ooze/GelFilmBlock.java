package com.cybersicilian.exile_frontier.boss.ooze;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A puddle of the Ooze Regent's gel film ({@code regent_gel}, docs/bosses/02-ooze-regent.md § Attacks): a skin of
 * clear gel a pixel deep on the floor, left where a glob splats, a Double Settle lands or the Sky Slam's bulb comes
 * down. Anyone walking through it goes at half speed (a block speed factor, as honey's), but jumping still works: its
 * jump factor is whole. No collision, no drops: it is the fight's, laid and taken up
 * by {@link GelFilm} on its own clock, and it goes if the floor under it does.
 */
public class GelFilmBlock extends Block {
    public static final MapCodec<GelFilmBlock> CODEC = simpleCodec(GelFilmBlock::new);
    /** Walking speed kept in the film (its block speed factor, set where it is registered); jumps are untouched. */
    static final float KEPT = 0.5F;
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);

    public GelFilmBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction from, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return from == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, from, neighbour, level, pos, neighbourPos);
    }
}
