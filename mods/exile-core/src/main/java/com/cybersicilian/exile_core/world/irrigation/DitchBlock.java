package com.cybersicilian.exile_core.world.irrigation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A dug channel (#475 step 3): dirt cut a quarter down. {@link #WET} shows whether its run reaches a store holding
 * water; while it does, each random tick keeps the farmland within 4 moist. It has no item: a shovel digs it and it
 * breaks back to dirt.
 */
public final class DitchBlock extends Block {
    public static final BooleanProperty WET = BooleanProperty.create("wet");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);
    /** Ticks between a change beside the ditch and its wet check. */
    private static final int SETTLE = 10;

    public DitchBlock(Properties props) {
        super(props);
        BlockState state = stateDefinition.any().setValue(WET, false);
        for (var d : Irrigators.sides()) state = state.setValue(ClayLining.side(d), false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WET);
        for (var d : Irrigators.sides()) builder.add(ClayLining.side(d));
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        BlockState result = state;
        for (var side : Irrigators.sides())
            result = result.setValue(ClayLining.side(rotation.rotate(side)), state.getValue(ClayLining.side(side)));
        return result;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        BlockState result = state;
        for (var side : Irrigators.sides())
            result = result.setValue(ClayLining.side(mirror.mirror(side)), state.getValue(ClayLining.side(side)));
        return result;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) { return true; }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos, this, SETTLE);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (dir == Direction.UP && level instanceof ServerLevel server
                && com.cybersicilian.exile_core.skills.FieldMarks.markedAt(server, pos.above(), "sluice"))
            Ditches.refreshRun(server, pos);
        if (dir.getAxis().isHorizontal()) {
            if (!level.isClientSide()) level.scheduleTick(pos, this, SETTLE);
            if (state.getValue(ClayLining.side(dir)) && !ClayLining.bank(neighbour))
                return state.setValue(ClayLining.side(dir), false);
        }
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { refresh(state, level, pos); }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (refresh(state, level, pos)) Ditches.moisten(level, pos);
    }

    /** Sets {@link #WET} from the run's stores; returns whether the ditch is wet. */
    private static boolean refresh(BlockState state, ServerLevel level, BlockPos pos) {
        boolean wet = Ditches.fed(level, pos);
        if (state.getValue(WET) != wet) {
            level.setBlock(pos, state.setValue(WET, wet), Block.UPDATE_ALL);
            if (wet) {
                Ditches.moisten(level, pos);
                level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 4, 0.3, 0.0, 0.3, 0.0);
            }
        }
        return wet;
    }
}
