package com.cybersicilian.exile_wilderness.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.StringRepresentable;

/**
 * A log strap: two cords lashed across the top of a block, the way a woodpile or a bundle of logs is tied down. It
 * replaces the vanilla rail that structure builders lay on logs as a strap ({@link #fromRail}), so rails turn up only
 * where a track runs. Lies along a horizontal axis, has no collision, and needs a sturdy top face under it.
 *
 * <p>{@link #RISE} drapes the strap: flat on the block below, then up the face of the higher log beside it, toward the
 * axis's positive or negative end. It stands in for the sloped rails a woodpile's straps are built from where they climb
 * from the ground onto the pile, or from a lower log onto a higher one (Ian, 2026-12-11: "why are you using rails
 * instead of straps").
 */
public final class LogStrapBlock extends Block {
    public static final MapCodec<LogStrapBlock> CODEC = simpleCodec(LogStrapBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<Rise> RISE = EnumProperty.create("rise", Rise.class);
    private static final VoxelShape SHAPE = box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);

    /** Where a draped strap climbs: nowhere (flat), or up the face toward the axis's positive or negative end. */
    public enum Rise implements StringRepresentable {
        NONE("none"), POSITIVE("positive"), NEGATIVE("negative");

        private final String name;

        Rise(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        Rise flip() {
            return this == POSITIVE ? NEGATIVE : this == NEGATIVE ? POSITIVE : NONE;
        }
    }

    public LogStrapBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(RISE, Rise.NONE));
    }

    @Override
    protected MapCodec<LogStrapBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, RISE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        // Laid against a log's side, it climbs that log: drape it.
        boolean climbs = context.getLevel().getBlockState(context.getClickedPos().relative(facing)).is(BlockTags.LOGS);
        Rise rise = !climbs ? Rise.NONE
                : facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? Rise.POSITIVE : Rise.NEGATIVE;
        return strap(facing.getAxis(), rise);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    /**
     * A quarter turn swaps the axis; a climb toward +X (east) turns clockwise to +Z (south), +Z to -X (west), and so on,
     * so the sign flips going from Z to X clockwise and from X to Z counter-clockwise. A half turn flips the climb.
     */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction.Axis axis = state.getValue(AXIS);
        Rise rise = state.getValue(RISE);
        return switch (rotation) {
            case CLOCKWISE_90 -> state.setValue(AXIS, other(axis)).setValue(RISE, axis == Direction.Axis.Z ? rise.flip() : rise);
            case COUNTERCLOCKWISE_90 -> state.setValue(AXIS, other(axis)).setValue(RISE, axis == Direction.Axis.X ? rise.flip() : rise);
            case CLOCKWISE_180 -> state.setValue(RISE, rise.flip());
            default -> state;
        };
    }

    /** Mirroring across an axis flips a climb that runs along it. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction.Axis axis = state.getValue(AXIS);
        boolean flips = (mirror == Mirror.LEFT_RIGHT && axis == Direction.Axis.Z)
                || (mirror == Mirror.FRONT_BACK && axis == Direction.Axis.X);
        return flips ? state.setValue(RISE, state.getValue(RISE).flip()) : state;
    }

    private static Direction.Axis other(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    /**
     * The strap standing in for a rail (in the same frame, so the template's rotation still applies): flat for a
     * straight rail, draped up toward the high end for a sloped one; null for a curve, which is track.
     */
    @Nullable
    public BlockState fromRail(RailShape shape) {
        return switch (shape) {
            case NORTH_SOUTH -> strap(Direction.Axis.Z, Rise.NONE);
            case EAST_WEST -> strap(Direction.Axis.X, Rise.NONE);
            case ASCENDING_NORTH -> strap(Direction.Axis.Z, Rise.NEGATIVE);
            case ASCENDING_SOUTH -> strap(Direction.Axis.Z, Rise.POSITIVE);
            case ASCENDING_EAST -> strap(Direction.Axis.X, Rise.POSITIVE);
            case ASCENDING_WEST -> strap(Direction.Axis.X, Rise.NEGATIVE);
            default -> null;
        };
    }

    /** The horizontal direction a sloped rail climbs toward, or null for a flat or curved one. */
    @Nullable
    public static Direction climb(RailShape shape) {
        return switch (shape) {
            case ASCENDING_NORTH -> Direction.NORTH;
            case ASCENDING_SOUTH -> Direction.SOUTH;
            case ASCENDING_EAST -> Direction.EAST;
            case ASCENDING_WEST -> Direction.WEST;
            default -> null;
        };
    }

    private BlockState strap(Direction.Axis axis, Rise rise) {
        return defaultBlockState().setValue(AXIS, axis).setValue(RISE, rise);
    }
}
