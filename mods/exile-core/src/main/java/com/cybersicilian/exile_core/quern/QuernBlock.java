package com.cybersicilian.exile_core.quern;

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
import net.minecraft.world.item.Items;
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
 * The grain ladder's crank rung (docs/progression/processing-ladders.md, grain; #2331): a rotary quern, two round
 * stones on a timber stand. Use grain on it to fill the eye of the upper stone (a stack at a time); turn the handle (an
 * empty hand on the handle) and the stones grind one grain after another into meal, which runs out into the tray at
 * the front. An empty hand on the tray takes it. Hoppers and Create's funnels feed the eye and empty the tray through
 * its item handler; a Create deployer on the handle turns it; a townsperson works it as a station. Parts, not sneak
 * modes: {@link #CRANK}, {@link #TRAY}, the stones.
 */
public class QuernBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<QuernBlock> CODEC = simpleCodec(QuernBlock::new);
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");
    static final String CRANK = "crank";
    static final String TRAY = "tray";
    /** As it faces north: the handle standing on the upper stone's east rim, the tray at the front (north). */
    private static final List<Part> PARTS = List.of(Part.of(CRANK, 10, 12, 6, 14, 16, 10), Part.of(TRAY, 2, 0, 0, 14, 4, 3),
            Part.of("stones", 0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(2, 0, 3, 14, 6, 15),      // stand
            Block.box(3, 6, 4, 13, 12, 14),     // the two stones
            Block.box(2, 0, 0, 14, 3, 3),       // tray
            Block.box(11, 12, 7, 13, 16, 9)));  // handle

    public QuernBlock(Properties props) {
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new QuernBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!Grinding.isGrain(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel) || !(level.getBlockEntity(pos) instanceof QuernBlockEntity quern)) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!quern.offer(Worker.of((ServerPlayer) player), held) && player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.FULL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(pos) instanceof QuernBlockEntity quern)) {
            return InteractionResult.SUCCESS;
        }
        Worker who = Worker.of((ServerPlayer) player);
        boolean onTray = Part.is(TRAY, state, pos, hit.getLocation());
        boolean onCrank = Part.is(CRANK, state, pos, hit.getLocation());
        if (onTray || !onCrank && !quern.hasGrain()) {
            if (quern.handOut(who)) Cue.took(sl, pos);
            else if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.EMPTY);
        } else if (!quern.stroke(who, ItemStack.EMPTY) && player instanceof ServerPlayer sp && !quern.hasGrain()) {
            Cue.want(sp, pos, new ItemStack(Items.WHEAT));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof QuernBlockEntity quern) quern.spill();
        super.onRemove(state, level, pos, next, moved);
    }
}
