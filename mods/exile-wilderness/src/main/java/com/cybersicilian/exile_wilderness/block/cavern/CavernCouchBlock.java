package com.cybersicilian.exile_wilderness.block.cavern;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Connecting stone settee / classical symposium kline ({@code larvikite_couch} and {@code marble_kline}). Joins
 * side-by-side along its facing axis into {@code single}, {@code left}, {@code middle} and {@code right} spans,
 * raising bolster/stone armrests only on exposed outer ends.
 */
public class CavernCouchBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
    public static final MapCodec<CavernCouchBlock> CODEC = simpleCodec(CavernCouchBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    private static final VoxelShape SEAT = Block.box(0, 0, 1, 16, 8, 15);
    private static final VoxelShape SHAPE_N = Shapes.or(SEAT, Block.box(0, 8, 12, 16, 14, 15));
    private static final VoxelShape SHAPE_S = Shapes.or(SEAT, Block.box(0, 8, 1, 16, 14, 4));
    private static final VoxelShape SHAPE_E = Shapes.or(SEAT, Block.box(1, 8, 0, 4, 14, 16));
    private static final VoxelShape SHAPE_W = Shapes.or(SEAT, Block.box(12, 8, 0, 15, 14, 16));

    public enum Part implements StringRepresentable {
        SINGLE("single"),
        LEFT("left"),
        MIDDLE("middle"),
        RIGHT("right");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public CavernCouchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(PART, Part.SINGLE).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        boolean water = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        BlockState base = defaultBlockState().setValue(FACING, facing).setValue(WATERLOGGED, water);
        return base.setValue(PART, computePart(ctx.getLevel(), ctx.getClickedPos(), facing));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (dir.getAxis().isHorizontal()) {
            return state.setValue(PART, computePart(level, pos, state.getValue(FACING)));
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    private Part computePart(BlockGetter level, BlockPos pos, Direction facing) {
        // Viewed from the front of the couch (looking opposite to `facing`), left is `facing.getClockWise()`.
        boolean leftJoined = sameCouch(level.getBlockState(pos.relative(facing.getClockWise())), facing);
        boolean rightJoined = sameCouch(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing);
        if (leftJoined && rightJoined) return Part.MIDDLE;
        if (leftJoined) return Part.RIGHT;
        if (rightJoined) return Part.LEFT;
        return Part.SINGLE;
    }

    private boolean sameCouch(BlockState other, Direction facing) {
        return other.is(this) && other.getValue(FACING) == facing;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_S;
            case EAST -> SHAPE_E;
            case WEST -> SHAPE_W;
            default -> SHAPE_N;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return CavernSeatEntity.sit(level, pos, player, state.getValue(FACING), 0.44);
    }
}
