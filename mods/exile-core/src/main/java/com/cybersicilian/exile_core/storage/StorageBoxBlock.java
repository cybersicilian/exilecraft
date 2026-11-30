package com.cybersicilian.exile_core.storage;

import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.util.List;
import com.cybersicilian.exile.rules.Ammo;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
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
 * 18 slots; one per wood). Both hold only items you can't place. They open the plain chest screen for now; the
 * in-world tray the bible asks for comes with the surfaces framework. The hide sack (one row) is picked up with its
 * contents inside: the first container you can move full.
 */
public class StorageBoxBlock extends BaseEntityBlock {
    public static final MapCodec<StorageBoxBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 6).fieldOf("rows").forGetter(StorageBoxBlock::rows),
            Codec.intRange(1, 54).fieldOf("slots").forGetter(StorageBoxBlock::slots),
            Codec.BOOL.optionalFieldOf("carried", false).forGetter(StorageBoxBlock::carried),
            TagKey.codec(Registries.ITEM).optionalFieldOf("holds").forGetter(b -> Optional.ofNullable(b.holds)),
            Codec.STRING.xmap(Ammo.Kind::valueOf, Ammo.Kind::name).optionalFieldOf("refills").forGetter(b -> Optional.ofNullable(b.refills)),
            propertiesCodec()).apply(i, (rows, slots, carried, holds, refills, p) ->
                    new StorageBoxBlock(rows, slots, carried, holds.orElse(null), refills.orElse(null), p)));
    private static final VoxelShape BASKET = box(2, 0, 2, 14, 9, 14);

    private final int rows;
    private final int slots;
    private final boolean carried;
    private final TagKey<Item> holds;
    private final Ammo.Kind refills;

    /**
     * {@code slots}: how many of the screen's slots take items (storage is a premium: the rest show as closed).
     * {@code carried}: picked up with its contents inside (the hide sack) instead of spilling them.
     */
    public StorageBoxBlock(int rows, int slots, boolean carried, Properties props) {
        this(rows, slots, carried, null, null, props);
    }

    /**
     * An ammo store ({@code docs/ammo-and-turrets.md}): {@code holds} is the only tag it takes, placeable or not (CBC's
     * shells and charges are blocks); {@code refills}, when set, is the worn ammo slot kind that opening it tops up.
     */
    public StorageBoxBlock(int rows, int slots, boolean carried, TagKey<Item> holds, Ammo.Kind refills, Properties props) {
        super(props);
        this.rows = rows;
        this.slots = Math.min(slots, rows * 9);
        this.carried = carried;
        this.holds = holds;
        this.refills = refills;
    }

    /** The one tag this box takes, or {@code null} for any item the items-only rule allows. */
    public TagKey<Item> holds() { return holds; }

    /** The ammo slot kind opening this box refills, or {@code null}. */
    public Ammo.Kind refills() { return refills; }

    /** A wooden crate (a full block) rather than a basket or sack. */
    protected boolean crate() { return slots >= 6 || holds != null; }

    /** Whether clients draw what it holds (racks, the brew shelf, set-down brews): its changes are sent to them. */
    public boolean shown() { return false; }

    /** The most one slot holds (the item's own stack size still caps it). */
    public int perSlot() { return net.minecraft.world.item.Item.ABSOLUTE_MAX_STACK_SIZE; }

    /** Slots that take items. */
    public int slots() { return slots; }

    /** Whether breaking it keeps the contents inside the item. */
    public boolean carried() { return carried; }

    /** Rows of nine slots. */
    public int rows() { return rows; }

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
        if (level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
            // Opening an ammo store tops up the worn slots of its kind first: the refill costs no click of its own.
            if (refills != null) com.cybersicilian.exile_core.gear.AmmoRefills.fromStore(player, refills, box);
            player.openMenu(box);
            level.playSound(null, pos, crate() ? SoundEvents.BARREL_OPEN : SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.6f, 1f);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
                if (!carried) Containers.dropContents(level, pos, box);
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
        lines.add(Component.translatable("exile_core.storage.slots", slots).withStyle(ChatFormatting.GRAY));
        if (holds != null) lines.add(Component.translatable("exile_core.storage.holds." + holds.location().getPath().replace('/', '.'))
                .withStyle(ChatFormatting.GRAY));
        if (refills != null) lines.add(Component.translatable("exile_core.storage.refills").withStyle(ChatFormatting.GRAY));
        if (carried) lines.add(Component.translatable("exile_core.storage.carried").withStyle(ChatFormatting.GRAY));
    }
}
