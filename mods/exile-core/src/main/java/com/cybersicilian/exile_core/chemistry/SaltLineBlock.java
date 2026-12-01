package com.cybersicilian.exile_core.chemistry;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A salt line (#1126, docs/progression/chemistry-early.md §3.4): salt sprinkled on the ground like redstone dust,
 * joining the lines beside it. Mobs in {@link SaltLine#WARDED} won't path across it or the block around it; everything
 * else walks over. Rain falling on it (a random tick) and flowing water wash it away, so a ward is upkeep, not a wall.
 *
 * <p>Path types are cached per position with no mob, so the line reports {@link #WARD}, vanilla's wither rose and
 * dripstone type: no vanilla mob minds it (malus 0), it carries to the space above and beside the line, and warded
 * mobs get malus -1 for it when they join a level ({@link SaltLine}).
 */
public final class SaltLineBlock extends Block {
    public static final MapCodec<SaltLineBlock> CODEC = simpleCodec(SaltLineBlock::new);
    static final PathType WARD = PathType.DAMAGE_CAUTIOUS;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public SaltLineBlock(Properties properties) {
        super(properties);
        BlockState s = stateDefinition.any();
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(d), false);
        registerDefaultState(s);
    }

    @Override
    protected MapCodec<SaltLineBlock> codec() { return CODEC; }

    static BooleanProperty side(Direction d) { return PipeBlock.PROPERTY_BY_DIRECTION.get(d); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        for (Direction d : Direction.Plane.HORIZONTAL) b.add(side(d));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return joined(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos());
    }

    /** The state with each side joined to a salt line beside it. */
    BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) state = state.setValue(side(d), level.getBlockState(pos.relative(d)).is(this));
        return state;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (dir == Direction.DOWN) return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
        return dir.getAxis().isHorizontal() ? state.setValue(side(dir), neighbour.is(this)) : state;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return true; }

    /** Rain dissolves it: about a minute's rain clears a line block, at vanilla's random tick speed. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isRainingAt(pos)) level.removeBlock(pos, false);
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) { return WARD; }
}
