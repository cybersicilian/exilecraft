package com.cybersicilian.exile_core.storage;

import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.util.List;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Act 0 item storage (design bible: Storage): the woven basket (one row, 9 slots) and the wooden crate (two rows,
 * 18 slots; one per wood). Both hold only items you can't place. No screen: an empty hand stands its tray up over it,
 * and use with something in hand puts that in ({@link BoxTray}, #167). The hide sack (one row) is picked up with its
 * contents inside: the first container you can move full.
 */
public class StorageBoxBlock extends BaseEntityBlock {
    public static final MapCodec<StorageBoxBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 6).fieldOf("rows").forGetter(StorageBoxBlock::rows),
            Codec.intRange(1, 54).fieldOf("slots").forGetter(StorageBoxBlock::slots),
            Codec.BOOL.optionalFieldOf("carried", false).forGetter(StorageBoxBlock::carried),
            TagKey.codec(Registries.ITEM).optionalFieldOf("holds").forGetter(b -> Optional.ofNullable(b.holds)),
            propertiesCodec()).apply(i, (rows, slots, carried, holds, p) -> new StorageBoxBlock(rows, slots, carried, holds.orElse(null), p)));
    private static final VoxelShape BASKET = box(2, 0, 2, 14, 9, 14);

    private final int rows;
    private final int slots;
    private final boolean carried;
    private final TagKey<Item> holds;

    /**
     * {@code slots}: how many of the screen's slots take items (storage is a premium: the rest show as closed).
     * {@code carried}: picked up with its contents inside (the hide sack) instead of spilling them.
     */
    public StorageBoxBlock(int rows, int slots, boolean carried, Properties props) {
        this(rows, slots, carried, null, props);
    }

    /** A store of one tag only, placeable or not (an ammo store: CBC's shells and charges are blocks; a gear rack). */
    public StorageBoxBlock(int rows, int slots, boolean carried, TagKey<Item> holds, Properties props) {
        super(props);
        this.rows = rows;
        this.slots = Math.min(slots, rows * 9);
        this.carried = carried;
        this.holds = holds;
    }

    /** The one tag this box takes, or {@code null} for any item the items-only rule allows. */
    public TagKey<Item> holds() { return holds; }

    /** A wooden crate (a full block) rather than a basket or sack. */
    protected boolean crate() { return slots >= 6 || holds != null; }

    /** Whether clients draw what it holds (racks, the brew shelf, set-down brews): its changes are sent to them. */
    public boolean shown() { return false; }

    /** The most one slot holds (the item's own stack size still caps it). */
    public int perSlot() { return net.minecraft.world.item.Item.ABSOLUTE_MAX_STACK_SIZE; }

    /** Slots that take items at Plain, the grade of an unmarked container. */
    public int slots() { return slots; }

    /**
     * Whether this is a graded item store (#3436): any box that takes what the items-only rule allows. Racks, shelves and
     * ammo stores hold their places, not a grade.
     */
    public boolean graded() { return holds == null && !shown(); }

    /** Slots each grade adds (StorageGrade): 2 for a chest-sized store of nine or more, 1 for the small ones. */
    public int step() { return slots >= 9 ? 2 : 1; }

    /** The base slots, at Rough, so Plain is {@link #slots()}. */
    public int base() { return graded() ? Math.max(1, slots - step()) : slots; }

    /** Slots that take items at {@code grade}. */
    public int slots(com.cybersicilian.exile.rules.forging.ForgeQuality grade) {
        return graded() ? StorageGrade.slots(base(), step(), grade) : slots;
    }

    /** Whether breaking it keeps the contents inside the item. */
    public boolean carried() { return carried; }

    /** Rows of nine slots: enough for a Masterwork's slots when graded. */
    public int rows() { return graded() ? Math.max(rows, (StorageGrade.most(base(), step()) + 8) / 9) : rows; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return crate() ? Shapes.block() : BASKET;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StorageBoxBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box && player instanceof ServerPlayer sp) BoxTray.open(sp, box);
        return InteractionResult.CONSUME;
    }

    /** Use with something in hand puts it in; what the box refuses (a placeable block) is used as usual, set down beside it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) || !BoxTray.takes(box, held)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) BoxTray.put(sp, box, held);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
                if (!box.carried()) Containers.dropContents(level, pos, box);
                box.overflow().forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack));
                level.updateNeighbourForOutputSignal(pos, this);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        com.cybersicilian.exile.rules.forging.ForgeQuality grade = StorageGrade.of(stack);
        lines.add(Component.translatable("exile_core.storage.slots", slots(grade)).withStyle(ChatFormatting.GRAY));
        if (graded()) StorageGrade.describe(grade, lines);
        if (holds != null) lines.add(Component.translatable("exile_core.storage.holds." + holds.location().getPath().replace('/', '.'))
                .withStyle(ChatFormatting.GRAY));
        if (carried) lines.add(Component.translatable("exile_core.storage.carried").withStyle(ChatFormatting.GRAY));
    }
}
