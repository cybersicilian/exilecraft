package com.cybersicilian.exile_core.work;

import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import java.util.List;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.Vector3f;

/**
 * The Work Crate (docs/station-work.md, #688): a plank crate whose lid is marked in charcoal, <i>in</i> (an arrow
 * onto a bar) or <i>out</i> (an arrow leaving it). Set against a station, it is what the station's worker draws from
 * or fills ({@link WorkCrates}).
 *
 * <ul>
 *   <li>The board on its lid, holding something: set one of it there as the sample (haulers keep an <i>in</i> crate
 *       stocked with its sample; an <i>out</i> crate's sample at a crafting station names what to make). Empty-handed:
 *       take the sample back.</li>
 *   <li>The marked board on its side: turn it over, arrow down for <i>in</i>, up for <i>out</i>.</li>
 *   <li>Anywhere else: open it (one row of nine); its lid lifts while it is open.</li>
 * </ul>
 */
public class WorkCrateBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<WorkCrateBlock> CODEC = simpleCodec(WorkCrateBlock::new);
    public static final EnumProperty<WorkMark> MARK = EnumProperty.create("mark", WorkMark.class);
    /** The lid's {@link Worktop} slot for the sample. */
    public static final String SAMPLE = "sample";
    private static final List<Part> PARTS = List.of(Part.of(SAMPLE, 4, 15, 2, 12, 16, 7),
            Part.of("mark", 4, 3, 0, 12, 11, 1), Part.of("mark", 4, 3, 15, 12, 11, 16));
    /** Where the sample lies, from the top's middle: on the lid's board. */
    private static final Vector3f ON_BOARD = new Vector3f(0, 0, (4.5f - 8) / 16);

    public WorkCrateBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(MARK, WorkMark.IN));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(MARK); }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public List<Part> parts(BlockState state) { return PARTS; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WorkCrateBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(pos) instanceof WorkCrateBlockEntity crate)) {
            return InteractionResult.PASS;
        }
        String part = Part.at(state, pos, hit.getLocation()).map(Part::name).orElse("");
        if (part.equals("mark")) {
            level.setBlock(pos, state.setValue(MARK, state.getValue(MARK).next()), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.3f);
            return InteractionResult.CONSUME;
        }
        if (part.equals(SAMPLE)) {
            ItemStack sample = Worktop.take(sl, pos, SAMPLE, player);
            if (!sample.isEmpty() && !player.getInventory().add(sample)) player.drop(sample, false);
            if (!sample.isEmpty()) return InteractionResult.CONSUME;
        }
        if (!crate.touchesStation() && player instanceof ServerPlayer sp) {
            // away from a station it takes nothing (#2549): say so, and open only to give back what it holds
            Cue.no(sp, pos, Why.PLACE);
            if (crate.isEmpty()) return InteractionResult.CONSUME;
        }
        player.openMenu(crate);
        level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.6f, 1f);
        return InteractionResult.CONSUME;
    }

    /** Something held to the lid's board becomes its sample; held anywhere else, the crate opens as for an empty hand. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty() || !Part.is(SAMPLE, state, pos, hit.getLocation())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl)) return ItemInteractionResult.SUCCESS;
        ItemStack previous = Worktop.take(sl, pos, SAMPLE, player);
        setSample(sl, pos, held);
        if (!player.getAbilities().instabuild) held.shrink(1);
        if (!previous.isEmpty() && !player.getInventory().add(previous)) player.drop(previous, false);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
        return ItemInteractionResult.CONSUME;
    }

    /** Sets one of {@code held} on the lid as its sample; returns the sample it replaces (or empty). */
    public static ItemStack setSample(ServerLevel level, BlockPos pos, ItemStack held) {
        return Worktop.place(level, pos, SAMPLE, held.copyWithCount(1), new Vector3f(ON_BOARD));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WorkCrateBlockEntity crate) {
            Containers.dropContents(level, pos, crate);
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
