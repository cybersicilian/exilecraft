package com.cybersicilian.exile_wilderness.block.mushroom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The sulphur shelf (#1709): a bracket fungus that stands on the top of a log, wild on the Fogwood's deadfall. It is
 * perennial, unlike the woodland mushrooms' flushes, and creeps slowly along dead wood: a shelf set on a log colonises
 * the logs beside it, a few to a patch. Its item is the shelf itself, food and an Alchemy reagent.
 */
public class SulphurShelfBlock extends Block {
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 7, 15);
    /** It spreads on one random tick in SPREAD_ODDS, unless more than CROWD shelves (itself too) stand within two blocks. */
    private static final int SPREAD_ODDS = 25, CROWD = 3;

    public SulphurShelfBlock(Properties properties) {
        super(properties.randomTicks());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Only on dead wood's top: a log beneath, whatever its wood. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.LOGS);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos from) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(SPREAD_ODDS) != 0) return;
        int near = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
            if (level.getBlockState(p).is(this) && ++near > CROWD) return;
        }
        BlockPos to = pos.offset(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
        if (level.isEmptyBlock(to) && state.canSurvive(level, to)) level.setBlock(to, state, Block.UPDATE_ALL);
    }
}
