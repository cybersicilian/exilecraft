package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Foundry's working pieces, modelled as what they are (tools/textures/works_foundry.py; DESIGN-CALLS § The Foundry,
 * vibrant at every level). Scenery: each mines to itself for building and does what the thing itself would do, no more.
 * The ladle and the jack are its automata, moving on the clock (FoundryWorksEntity).
 */
public final class FoundryWorks {
    /**
     * The metal in a mould or a ladle has set: drawn as cast bell-bronze, unlit, and a cold ladle pours no more. The
     * Keeper's Hall goes cold when the Keeper falls (KeepersHallCools, #1893).
     */
    public static final BooleanProperty COLD = BooleanProperty.create("cold");

    private FoundryWorks() {
    }

    /** The Foundry's molten metal: Exile Tinkers' molten bellbronze where it is installed, lava where it isn't. */
    static BlockState molten() {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("exile_tinkers", "molten_bellbronze"))
                .map(Block::defaultBlockState).orElse(Blocks.LAVA.defaultBlockState());
    }

    /** The box (x0, y0, z0, x1, y1, z1), drawn facing north, turned to face {@code facing}. */
    static VoxelShape turned(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    /** A loam bell mould, freshly poured, its cup still glowing: it stands where it was set. */
    public static final class BellMould extends Block {
        private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15), Block.box(2.5, 3, 2.5, 13.5, 15.5, 13.5));

        public BellMould(BlockBehaviour.Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(COLD, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(COLD);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    /**
     * A casting ladle of molten bell-metal, hung from whatever is over it (a chain, a beam), as a lantern hangs. Over a pit
     * of molten metal three below it, it pours on its own cycle (FoundryWorksEntity): the bowl tips on the bail and a
     * stream runs down into the pit.
     */
    public static final class CastingLadle extends FacingEntityBlock {
        public static final MapCodec<CastingLadle> CODEC = simpleCodec(CastingLadle::new);

        public CastingLadle(BlockBehaviour.Properties properties) {
            super(Block.box(2, 2, 2, 14, 16, 14), properties);
            registerDefaultState(defaultBlockState().setValue(COLD, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(COLD);
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = super.getStateForPlacement(context);
            return state != null && state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos,
                                         BlockPos otherPos) {
            return dir == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                    : super.updateShape(state, dir, other, level, pos, otherPos);
        }

        @Override
        protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
            return Shapes.empty();
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new FoundryWorksEntity(pos, state);
        }
    }

    /**
     * A bell jack, the order's clock figure: a bronze founder on a bracket who strikes the bell beside him once for each
     * hour, as the jacks on old church clocks do. Set it against a wall, facing you.
     */
    public static final class BellJack extends FacingEntityBlock {
        public static final MapCodec<BellJack> CODEC = simpleCodec(BellJack::new);

        public BellJack(BlockBehaviour.Properties properties) {
            super(Shapes.or(Block.box(2, 2, 14, 14, 14, 16), Block.box(2, 2, 9.5, 15, 15, 14)), properties);
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new FoundryWorksEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide ? null
                    : createTickerHelper(type, FrontierRegistries.WORKS_ENTITY.get(), FoundryWorksEntity::serverTick);
        }
    }

    /**
     * A bronze spout set in a wall, its mouth flared like a bell's. Fill it with water and it pours, as any waterlogged
     * block spills where its shape leaves the way open: here, out of its mouth.
     */
    public static final class BellSpout extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
        public static final MapCodec<BellSpout> CODEC = simpleCodec(BellSpout::new);
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

        public BellSpout(BlockBehaviour.Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, WATERLOGGED);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
            boolean wet = context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER;
            return defaultBlockState().setValue(FACING, facing).setValue(WATERLOGGED, wet);
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
            if (state.getValue(WATERLOGGED)) {
                level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            }
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos,
                                         BlockPos otherPos) {
            if (state.getValue(WATERLOGGED)) {
                level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            }
            return super.updateShape(state, dir, other, level, pos, otherPos);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            Direction f = state.getValue(FACING);
            return Shapes.or(turned(f, 3, 3, 14, 13, 13, 16), turned(f, 6.5, 8, 3, 9.5, 11, 14),
                    turned(f, 5, 6, 0.5, 11, 12.25, 3));
        }
    }
}
