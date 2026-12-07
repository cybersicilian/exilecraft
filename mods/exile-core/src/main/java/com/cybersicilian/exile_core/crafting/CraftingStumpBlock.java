package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.part.Part;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
 * the 2x2 and buys the five cells of ring 3 one at a time. The later grid stations (workbench, engineering bench,
 * grand assembly table) are this block with another {@link StationKind}: a bigger cap, the same hands-on grid. Everything happens on the block (see {@link CraftingEvents}):
 * use a cell to lay an item on it or take it back, sneak-use a bare cell to inlay it with coins, use the side to
 * work the recipe on the grid, or, with nothing laid out, to look over the recipe-card rack. One block per wood.
 * A bench with a shelf ({@link StationKind#shelf}) has two parts: its top (the grid, and the edge you work it from)
 * and the shelf under it, where things are kept in sight.
 *
 * <p>The grid faces whoever placed the stump: row 0 is the far edge, column 0 the left, as on a page on a table.
 */
public final class CraftingStumpBlock extends BaseEntityBlock implements Part.Parted {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /**
     * A bench's slate, hung on its flank under the top (#2556): an empty-handed use opens the station's machine panel
     * ({@link StationPanel}); a bench with no ladder (the Arcana bench) works that spot as any other side.
     */
    public static final String PLATE = "plate";
    private final StationKind kind;
    private final MapCodec<CraftingStumpBlock> codec;
    private final List<Part> parts;

    /** A crafting stump. */
    public CraftingStumpBlock(Properties props) { this(props, StationKind.STUMP); }

    /** A grid station of any kind (stump, workbench, engineering bench, grand assembly table). */
    public CraftingStumpBlock(Properties props, StationKind kind) {
        super(props);
        this.kind = kind;
        this.codec = simpleCodec(p -> new CraftingStumpBlock(p, kind));
        // the shelf first (where parts overlap the first is meant): its front face; every other side up to the top crafts (#2549)
        this.parts = kind.shelf() == null ? List.of() : List.of(
                kind.shelf().part(), Part.of(PLATE, 15, 4, 5, 16, 10, 11), Part.of("top", 0, 0, 0, 16, kind.top() * 16, 16));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public List<Part> parts(BlockState state) { return parts; }

    /** Whether a hit on this block lands on its shelf. */
    public static boolean onShelf(BlockState state, BlockPos pos, Vec3 hit) {
        return kind(state).shelf() != null && Part.is("shelf", state, pos, hit);
    }

    public StationKind kind() { return kind; }

    /** Which station file this block works by: its skill, reach, cell costs and the recipes it owns. */
    public net.minecraft.resources.ResourceLocation station() { return kind.id(); }

    /** The kind of station a block state is ({@link StationKind#STUMP} for anything else). */
    public static StationKind kind(BlockState state) {
        return state.getBlock() instanceof CraftingStumpBlock b ? b.kind : StationKind.STUMP;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return kind.shape(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CraftingStumpBlockEntity(pos, state); }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity be) {
            Containers.dropContents(level, pos, be.items());
            if (be.shelf() != null) Containers.dropContents(level, pos, be.shelf());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** The grid cell {row, col} under a point on the top face, or null on the rim. */
    @Nullable
    public static int[] cellAt(BlockState state, BlockPos pos, Vec3 hit) {
        StationKind k = kind(state);
        Direction front = state.getValue(FACING);
        Direction right = front.getCounterClockWise();
        float half = k.span() / 2, cell = k.cell();
        double dx = hit.x - pos.getX() - 0.5, dz = hit.z - pos.getZ() - 0.5;
        double across = dx * right.getStepX() + dz * right.getStepZ();
        double toward = dx * front.getStepX() + dz * front.getStepZ();
        int col = (int) Math.floor((across + half) / cell);
        int row = (int) Math.floor((toward + half) / cell);
        if (row < 0 || col < 0 || row >= k.cap() || col >= k.cap()) return null;
        return new int[]{row, col};
    }

    /** A cell's centre as {x, z} offsets from the block's centre. */
    public static float[] cellCentre(StationKind kind, Direction front, int row, int col) {
        Direction right = front.getCounterClockWise();
        float half = kind.span() / 2, cell = kind.cell();
        float across = -half + (col + 0.5f) * cell;
        float toward = -half + (row + 0.5f) * cell;
        return new float[]{across * right.getStepX() + toward * front.getStepX(), across * right.getStepZ() + toward * front.getStepZ()};
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        Long cells = stack.get(CraftingRegistry.CELLS.get());
        if (cells != null) {
            int owned = new CraftGrid(kind.cap(), cells).size();
            lines.add(Component.translatable("block.exile_core.crafting_stump.cells", owned, kind.cap() * kind.cap()).withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("block." + kind.id().getNamespace() + "." + kind.id().getPath() + ".tip").withStyle(ChatFormatting.GRAY));
        if (kind.shelf() != null) {
            lines.add(Component.translatable("block.exile_core.grid_bench.shelf", kind.shelf().size()).withStyle(ChatFormatting.GRAY));
        }
    }
}
