package com.cybersicilian.terramity.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block that faces the player who placed it, six ways ({@link #directional}) or four ({@link #horizontal}), with an
 * optional shape drawn for north and rotated for the rest, and optional waterlogging. Covers Terramity's one-way stones
 * and grate without a class each.
 */
public class FacingShapeBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    // The facing property has to exist before the block's state definition is built, which happens inside super(),
    // so the variant is passed through a thread-local rather than a field.
    private static final ThreadLocal<DirectionProperty> PENDING = new ThreadLocal<>();

    private final DirectionProperty facing;
    private final boolean waterlog;
    private final Map<Direction, VoxelShape> shapes;

    private FacingShapeBlock(Properties props, DirectionProperty facing, boolean waterlog, List<double[]> northBoxes) {
        super(withPending(props, facing));
        PENDING.remove();
        this.facing = facing;
        this.waterlog = waterlog;
        this.shapes = northBoxes == null || northBoxes.isEmpty() ? null : rotations(northBoxes);
        BlockState def = stateDefinition.any().setValue(facing, Direction.NORTH);
        registerDefaultState(waterlog ? def.setValue(WATERLOGGED, false) : def);
    }

    public static FacingShapeBlock directional(Properties props, boolean waterlog, List<double[]> boxes) {
        return new FacingShapeBlock(props, BlockStateProperties.FACING, waterlog, boxes);
    }

    public static FacingShapeBlock horizontal(Properties props, boolean waterlog, List<double[]> boxes) {
        return new FacingShapeBlock(props, BlockStateProperties.HORIZONTAL_FACING, waterlog, boxes);
    }

    private static Properties withPending(Properties props, DirectionProperty facing) {
        PENDING.set(facing);
        return props;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        throw new UnsupportedOperationException("FacingShapeBlock is built from the port's block table");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PENDING.get(), WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction dir = facing == BlockStateProperties.FACING
                ? ctx.getNearestLookingDirection().getOpposite()
                : ctx.getHorizontalDirection().getOpposite();
        boolean wet = waterlog && ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        return defaultBlockState().setValue(facing, dir).setValue(WATERLOGGED, wet);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (shapes == null) return Shapes.block();
        return shapes.getOrDefault(state.getValue(facing), Shapes.block());
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(this) || super.skipRendering(state, adjacent, side);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(facing, rot.rotate(state.getValue(facing)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(facing)));
    }

    /** North boxes turned to every direction: clockwise seen from above (x, z) → (16 - z, x); up and down tip it. */
    static Map<Direction, VoxelShape> rotations(List<double[]> north) {
        Map<Direction, VoxelShape> out = new EnumMap<>(Direction.class);
        for (Direction d : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : north) {
                double[] r = switch (d) {
                    case NORTH -> b;
                    case EAST -> new double[] {16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
                    case SOUTH -> new double[] {16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]};
                    case WEST -> new double[] {b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]};
                    case UP -> new double[] {b[0], 16 - b[5], b[1], b[3], 16 - b[2], b[4]};
                    case DOWN -> new double[] {b[0], b[2], 16 - b[4], b[3], b[5], 16 - b[1]};
                };
                shape = Shapes.or(shape, Block.box(r[0], r[1], r[2], r[3], r[4], r[5]));
            }
            out.put(d, shape.optimize());
        }
        return out;
    }
}
