package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The metal stock ladder's crank rung (docs/progression/processing-ladders.md, metal stock; #2337): a pair of hand
 * rolls and a drawing die on a timber bench, both geared to one crank on its side. Use ingots or plates on it to load
 * the feed (a stack at a time); turn the crank (an empty hand on the crank) and an ingot after another rolls flat into
 * plates, or a plate after another draws through the die into wire. They pile in the tray at the front, and an empty
 * hand on the tray takes them. Hoppers and Create's funnels load and empty it through its item handler; a Create
 * deployer aimed at the crank turns it; a townsperson works it as a station. Parts, not sneak modes: {@link #CRANK},
 * {@link #TRAY}, the bench.
 */
public class DrawingBenchBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<DrawingBenchBlock> CODEC = simpleCodec(DrawingBenchBlock::new);
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");
    static final String CRANK = "crank";
    static final String TRAY = "tray";
    /** As it faces north: the crank on the east side, the tray at the front (north), rolls and die between. */
    private static final List<Part> PARTS = List.of(Part.of(CRANK, 14, 4, 3, 16, 15, 13), Part.of(TRAY, 2, 2, 0, 14, 7, 3),
            Part.of("bench", 0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(1, 0, 0, 15, 9, 16),     // bench
            Block.box(3, 9, 5, 13, 14, 11),    // roll stand and die
            Block.box(14, 4, 3, 16, 15, 13))); // crank

    public DrawingBenchBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(LOADED, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HorizontalDirectionalBlock.FACING, LOADED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(HorizontalDirectionalBlock.FACING).get2DDataValue()];
    }

    @Override public List<Part> parts(BlockState state) { return PARTS; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DrawingBenchBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!MetalStock.isStock(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)
                || !(level.getBlockEntity(pos) instanceof DrawingBenchBlockEntity bench)) {
            return ItemInteractionResult.SUCCESS;
        }
        if (DrawingBenchBlockEntity.made(sl, held).isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!bench.offer(Worker.of(sp), held)) Cue.no(sp, pos, Why.FULL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)
                || !(level.getBlockEntity(pos) instanceof DrawingBenchBlockEntity bench)) {
            return InteractionResult.SUCCESS;
        }
        Worker who = Worker.of(sp);
        boolean onTray = Part.is(TRAY, state, pos, hit.getLocation());
        boolean onCrank = Part.is(CRANK, state, pos, hit.getLocation());
        if (onTray || !onCrank && !bench.hasStock()) {
            if (bench.handOut(who)) Cue.took(sl, pos);
            else Cue.no(sp, pos, Why.EMPTY);
        } else if (!bench.stroke(who, ItemStack.EMPTY)) {
            Cue.want(sp, pos, MetalStock.ingotSample());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof DrawingBenchBlockEntity bench) bench.spill();
        super.onRemove(state, level, pos, next, moved);
    }
}
