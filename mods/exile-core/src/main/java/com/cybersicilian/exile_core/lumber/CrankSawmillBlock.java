package com.cybersicilian.exile_core.lumber;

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
 * The wood ladder's crank rung (docs/progression/processing-ladders.md): a frame saw on a log carriage, worked by a
 * crank on its side. Use logs on it to load the carriage (a stack at a time); turn the crank (an empty hand on the
 * crank) and the blade rips one log after another into planks and sawdust, which pile in the tray at the front. An
 * empty hand on the tray takes them. Hoppers and Create's funnels load logs and empty the tray through its item
 * handler; a Create deployer aimed at the crank turns it; a townsperson works it as a station. Parts, not sneak modes
 * (Ian, 2026-12-02): {@link #CRANK}, {@link #TRAY}, the carriage.
 */
public class CrankSawmillBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<CrankSawmillBlock> CODEC = simpleCodec(CrankSawmillBlock::new);
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");
    static final String CRANK = "crank";
    static final String TRAY = "tray";
    /** As it faces north: the crank on the east side, the tray at the front (north), the carriage between. */
    private static final List<Part> PARTS = List.of(Part.of(CRANK, 14, 4, 3, 16, 15, 13), Part.of(TRAY, 2, 2, 0, 14, 7, 3),
            Part.of("carriage", 0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(1, 0, 0, 15, 5, 16),     // sill and carriage
            Block.box(1, 5, 7, 15, 16, 9),     // posts and crosshead
            Block.box(14, 4, 3, 16, 15, 13))); // crank

    public CrankSawmillBlock(Properties props) {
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CrankSawmillBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!Sawing.isLog(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel) || !(level.getBlockEntity(pos) instanceof CrankSawmillBlockEntity mill)) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!mill.offer(worker(player), held) && player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.FULL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(pos) instanceof CrankSawmillBlockEntity mill)) {
            return InteractionResult.SUCCESS;
        }
        Worker who = worker(player);
        boolean onTray = Part.is(TRAY, state, pos, hit.getLocation());
        boolean onCrank = Part.is(CRANK, state, pos, hit.getLocation());
        if (onTray || !onCrank && !mill.hasLogs()) {
            if (mill.handOut(who)) Cue.took(sl, pos);
            else if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.EMPTY);
        } else if (!mill.stroke(who, ItemStack.EMPTY) && player instanceof ServerPlayer sp) {
            Cue.want(sp, pos, new ItemStack(net.minecraft.world.level.block.Blocks.OAK_LOG));
        }
        return InteractionResult.SUCCESS;
    }

    /** A player at the mill; a deployer's fake player cranks as a worker that is never tired. */
    private static Worker worker(Player player) {
        return Worker.of((ServerPlayer) player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CrankSawmillBlockEntity mill) mill.spill();
        super.onRemove(state, level, pos, next, moved);
    }
}
