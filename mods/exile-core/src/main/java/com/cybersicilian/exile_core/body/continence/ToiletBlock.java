package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile_core.part.Part;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fired clay toilet (formed on the clay table, fired in the pit kiln). Use it with an empty hand to go; the night
 * soil collects in it, up to {@link #CAPACITY}, and anything over spills out. Use its {@link #PAN} (the foot of the
 * bowl, where the soil sits) with an empty hand to scoop it out, or put a hopper (or any pipe) under it to carry it off
 * to the fields; the {@link #SEAT} and tank are for going (#1842: parts, not a sneak mode). It is home furniture
 * (category {@code toilet}). The stored count is a blockstate, and breaking the toilet spills it; its block entity
 * keeps nothing and only shows the soil rising in the bowl (#1842).
 */
public final class ToiletBlock extends HorizontalDirectionalBlock implements WorldlyContainerHolder, Part.Parted,
        net.minecraft.world.level.block.EntityBlock {
    public static final int CAPACITY = 8;
    public static final IntegerProperty NIGHT_SOIL = IntegerProperty.create("night_soil", 0, CAPACITY);
    public static final MapCodec<ToiletBlock> CODEC = simpleCodec(ToiletBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(box(3, 0, 3, 13, 10, 13), box(2, 4, 0, 14, 16, 5));
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    static final String PAN = "pan";
    static final String SEAT = "seat";
    /** The bowl's foot (square, so the same whichever way it faces), then the seat, tank and the rest. */
    private static final List<Part> PARTS = List.of(Part.of(PAN, 3, 0, 3, 13, 6, 13), Part.of(SEAT, 0, 0, 0, 16, 16, 16));

    public ToiletBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(NIGHT_SOIL, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NIGHT_SOIL);
    }

    /** The front faces whoever places it; the tank goes against the wall behind. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction facing = state.getValue(FACING);
        int i = facing.get2DDataValue();
        if (SHAPES[i] == null) SHAPES[i] = rotate(facing);
        return SHAPES[i];
    }

    /** The model faces south with the tank to the north; turn the shape to match. */
    private static VoxelShape rotate(Direction facing) {
        int turns = (facing.get2DDataValue() + 4 - Direction.SOUTH.get2DDataValue()) % 4;
        VoxelShape shape = SHAPE;
        for (int t = 0; t < turns; t++) {
            VoxelShape[] out = {Shapes.empty()};
            shape.forAllBoxes((x0, y0, z0, x1, y1, z1) ->
                    out[0] = Shapes.or(out[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
            shape = out[0];
        }
        return shape;
    }

    @Override
    public List<Part> parts(BlockState state) { return PARTS; }

    /** Its block entity only draws the night soil rising in the bowl ({@link ToiletBlockEntity}). */
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ToiletBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (player.getMainHandItem().isEmpty() && Part.is(PAN, state, pos, hit.getLocation())) {
            int stored = state.getValue(NIGHT_SOIL);
            if (stored == 0) return InteractionResult.PASS;
            level.setBlock(pos, state.setValue(NIGHT_SOIL, 0), Block.UPDATE_ALL);
            Block.popResourceFromFace(level, pos, state.getValue(FACING), ContinenceEvents.nightSoil(stored));
            return InteractionResult.SUCCESS;
        }
        ContinenceEvents.goIntoToilet(sp, pos, state);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        int stored = state.getValue(NIGHT_SOIL);
        if (!state.is(newState.getBlock()) && stored > 0 && !level.isClientSide()) {
            Block.popResource(level, pos, ContinenceEvents.nightSoil(stored));
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(NIGHT_SOIL) * 15 / CAPACITY;
    }

    @Override
    public WorldlyContainer getContainer(BlockState state, LevelAccessor level, BlockPos pos) {
        return new Outlet(state, level, pos);
    }

    /** The stored night soil, taken from below; whatever is left is written back to the blockstate. */
    static final class Outlet extends SimpleContainer implements WorldlyContainer {
        private static final int[] SLOT = {0};
        private final BlockState state;
        private final LevelAccessor level;
        private final BlockPos pos;

        Outlet(BlockState state, LevelAccessor level, BlockPos pos) {
            super(1);
            this.state = state;
            this.level = level;
            this.pos = pos;
            int stored = state.getValue(NIGHT_SOIL);
            if (stored > 0) setItem(0, ContinenceEvents.nightSoil(stored));
        }

        @Override
        public int[] getSlotsForFace(Direction side) { return side == Direction.DOWN ? SLOT : new int[0]; }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return side == Direction.DOWN; }

        @Override
        public void setChanged() {
            super.setChanged();
            BlockState now = level.getBlockState(pos);
            if (!now.is(state.getBlock())) return;
            int left = Math.min(CAPACITY, getItem(0).getCount());
            if (now.getValue(NIGHT_SOIL) != left) level.setBlock(pos, now.setValue(NIGHT_SOIL, left), Block.UPDATE_ALL);
        }
    }
}
