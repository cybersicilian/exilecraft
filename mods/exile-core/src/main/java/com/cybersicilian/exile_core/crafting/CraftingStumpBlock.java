package com.cybersicilian.exile_core.crafting;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import com.cybersicilian.exile.rules.CraftGrid;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The crafting stump (design: Crafting, the grid): a log section with a 3x3 grid inlaid on its top. It starts with
 * the 2x2 and buys the five cells of ring 3 one at a time. Everything happens on the block (see {@link CraftingEvents}):
 * use a cell to lay an item on it or take it back, sneak-use a bare cell to inlay it with coins, use the side to
 * work the recipe on the grid, or, with nothing laid out, to look over the recipe-card rack. One block per wood.
 *
 * <p>The grid faces whoever placed the stump: row 0 is the far edge, column 0 the left, as on a page on a table.
 */
public final class CraftingStumpBlock extends BaseEntityBlock {
    public static final MapCodec<CraftingStumpBlock> CODEC = simpleCodec(CraftingStumpBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The work surface's height and the grid's cell size, in block units. */
    public static final float TOP = 12f / 16f;
    public static final float CELL = 4f / 16f;
    private static final float HALF_GRID = 6f / 16f;
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 12, 15);
    /** Which station file this block works by: its skill, reach, cell costs and the recipes it owns. */
    private final ResourceLocation station;

    public CraftingStumpBlock(Properties props) { this(props, StationAssignments.STUMP); }

    /** A station block on the stump's grid, working by another station file (the kitchen's prep table). */
    public CraftingStumpBlock(Properties props, ResourceLocation station) {
        super(props);
        this.station = station;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public ResourceLocation station() { return station; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CraftingStumpBlockEntity(pos, state); }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity be) {
            Containers.dropContents(level, pos, be.items());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** The grid cell {row, col} under a point on the top face, or null on the rim. */
    @Nullable
    public static int[] cellAt(BlockState state, BlockPos pos, Vec3 hit) {
        Direction front = state.getValue(FACING);
        Direction right = front.getCounterClockWise();
        double dx = hit.x - pos.getX() - 0.5, dz = hit.z - pos.getZ() - 0.5;
        double across = dx * right.getStepX() + dz * right.getStepZ();
        double toward = dx * front.getStepX() + dz * front.getStepZ();
        int col = (int) Math.floor((across + HALF_GRID) / CELL);
        int row = (int) Math.floor((toward + HALF_GRID) / CELL);
        if (row < 0 || col < 0 || row >= CraftingStumpBlockEntity.SIZE || col >= CraftingStumpBlockEntity.SIZE) return null;
        return new int[]{row, col};
    }

    /** A cell's centre as {x, z} offsets from the block's centre. */
    public static float[] cellCentre(Direction front, int row, int col) {
        Direction right = front.getCounterClockWise();
        float across = -HALF_GRID + (col + 0.5f) * CELL;
        float toward = -HALF_GRID + (row + 0.5f) * CELL;
        return new float[]{across * right.getStepX() + toward * front.getStepX(), across * right.getStepZ() + toward * front.getStepZ()};
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        Long cells = stack.get(CraftingRegistry.CELLS.get());
        if (cells != null) {
            int owned = new CraftGrid(CraftingStumpBlockEntity.SIZE, cells).size();
            int total = CraftingStumpBlockEntity.SIZE * CraftingStumpBlockEntity.SIZE;
            lines.add(Component.translatable("block.exile_core.crafting_stump.cells", owned, total).withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("block." + station.getNamespace() + "." + station.getPath() + ".tip").withStyle(ChatFormatting.GRAY));
    }
}
