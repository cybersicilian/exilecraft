package com.cybersicilian.exile_core.stoneworks;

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
 * The stone ladder's crank rung (docs/progression/processing-ladders.md § Stone, #2335): a frame saw over a stone
 * bed, its blade a plain iron strip that cuts with wet sand. Built as the crank sawmill is:
 * <ul>
 *   <li>Stone blocks used on it load the bed, a stack at a time; sand used on it goes into its grit box; a water
 *   bucket fills its trough.</li>
 *   <li>An empty hand on the {@link #CRANK} turns it: each block takes {@code Stone.CRANK_STONE_SAW}'s turns and is
 *   cut into slabs (two) or tiles, with a gravel of offcuts every eighth block, into the {@link #TRAY} at the front.</li>
 *   <li>An empty hand on the {@link #GUIDE} (the rip fence on the left) sets the cut: slabs or tiles.</li>
 *   <li>An empty hand on the tray takes what is in it.</li>
 * </ul>
 * Hoppers and Create's funnels load stone and sand and empty the tray through its item handler; a Create deployer
 * aimed at the crank turns it, and one holding a water bucket fills it; pipes fill the trough through its fluid
 * handler (#2681); a townsperson works it as a station. Parts,
 * not sneak modes (Ian, 2026-12-02).
 */
public class CrankStoneSawBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<CrankStoneSawBlock> CODEC = simpleCodec(CrankStoneSawBlock::new);
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");
    /** The trough holds water: its model draws the water over the dry trough (#2707). */
    public static final BooleanProperty WET = BooleanProperty.create("wet");
    static final String CRANK = "crank", TRAY = "tray", GUIDE = "guide";
    /** As it faces north: the crank on the east side, the tray at the front (north), the rip fence on the west. */
    private static final List<Part> PARTS = List.of(Part.of(CRANK, 14, 4, 3, 16, 15, 13), Part.of(TRAY, 2, 2, 0, 14, 7, 3),
            Part.of(GUIDE, 0, 4, 4, 3.8, 9, 14), Part.of("bed", 0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(1, 0, 0, 15, 6, 16),     // stone bed and its sill
            Block.box(1, 6, 7, 15, 16, 9),     // posts and the frame's crosshead
            Block.box(1, 4, 4, 3.75, 8, 13.5), // rip fence
            Block.box(14, 4, 3, 16, 15, 13))); // crank

    public CrankStoneSawBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(LOADED, false).setValue(WET, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HorizontalDirectionalBlock.FACING, LOADED, WET);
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CrankStoneSawBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel) || !(level.getBlockEntity(pos) instanceof CrankStoneSawBlockEntity saw)) {
            return ItemInteractionResult.SUCCESS;
        }
        Worker who = Worker.of((ServerPlayer) player);
        if (held.is(Items.WATER_BUCKET)) {
            if (!saw.water(who, held, player, hand)) Cue.no((ServerPlayer) player, pos, Why.FULL);
            return ItemInteractionResult.SUCCESS;
        }
        if (!saw.takes(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!saw.offer(who, held)) Cue.no((ServerPlayer) player, pos, Why.FULL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(pos) instanceof CrankStoneSawBlockEntity saw)) {
            return InteractionResult.SUCCESS;
        }
        Worker who = Worker.of((ServerPlayer) player);
        if (Part.is(GUIDE, state, pos, hit.getLocation())) {
            saw.toggle(who);
        } else if (Part.is(TRAY, state, pos, hit.getLocation()) || !Part.is(CRANK, state, pos, hit.getLocation()) && !saw.loaded()) {
            if (saw.handOut(who)) Cue.took(sl, pos);
            else if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.EMPTY);
        } else {
            saw.stroke(who, ItemStack.EMPTY);   // it cues what it lacks itself
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CrankStoneSawBlockEntity saw) saw.spill();
        super.onRemove(state, level, pos, next, moved);
    }
}
