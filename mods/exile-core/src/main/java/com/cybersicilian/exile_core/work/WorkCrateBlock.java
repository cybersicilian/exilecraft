package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
 *   <li>Use: open it (one row of nine).</li>
 *   <li>Sneak-use with an empty hand: take the lid's sample back, or with none there, turn the mark over.</li>
 *   <li>Sneak-use holding something: set one of it on the lid as the sample (haulers keep an <i>in</i> crate stocked
 *       with its sample; an <i>out</i> crate's sample at a crafting station names what to make). Handled in
 *       {@link WorkRegistry}, since a sneaking use with an item never reaches the block.</li>
 * </ul>
 */
public class WorkCrateBlock extends BaseEntityBlock {
    public static final MapCodec<WorkCrateBlock> CODEC = simpleCodec(WorkCrateBlock::new);
    public static final EnumProperty<WorkMark> MARK = EnumProperty.create("mark", WorkMark.class);
    /** The lid's {@link Worktop} slot for the sample. */
    public static final String SAMPLE = "sample";

    public WorkCrateBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(MARK, WorkMark.IN));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(MARK); }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WorkCrateBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(pos) instanceof WorkCrateBlockEntity crate)) {
            return InteractionResult.PASS;
        }
        if (!player.isShiftKeyDown()) {
            player.openMenu(crate);
            level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.6f, 1f);
            return InteractionResult.CONSUME;
        }
        ItemStack sample = Worktop.take(sl, pos, SAMPLE);
        if (!sample.isEmpty()) {
            if (!player.getInventory().add(sample)) player.drop(sample, false);
            return InteractionResult.CONSUME;
        }
        level.setBlock(pos, state.setValue(MARK, state.getValue(MARK).next()), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.7f, 1.2f);
        return InteractionResult.CONSUME;
    }

    /** Sets one of {@code held} on the lid as its sample; returns the sample it replaces (or empty). */
    public static ItemStack setSample(ServerLevel level, BlockPos pos, ItemStack held) {
        return Worktop.place(level, pos, SAMPLE, held.copyWithCount(1), new Vector3f());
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
