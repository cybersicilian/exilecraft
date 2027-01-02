package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.part.Stir;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A basket's, sack's, crate's or gear rack's contents: a row of nine of which only {@link #openSlots()} take items (see {@link StorageRules}). */
public final class StorageBoxBlockEntity extends BlockEntity implements KeepsState, Container, MenuProvider, ItemsOnly, Moves, Shows {
    /** An ammo crate's or a chest's lid, and the rattle of a rack. */
    public static final int LID = 0;
    /** Lifts when someone comes this near (blocks). */
    private static final double NEAR = 3;
    @Override
    public java.util.Set<String> spilledKeys() {
        return carried() ? java.util.Set.of("Overflow") : java.util.Set.of("Items", "Overflow");
    }

    private final PartState parts = new PartState(1);
    private final int rows;
    private int open;
    /** Its grade (#3436): Plain unless a bench made it otherwise. */
    private com.cybersicilian.exile.rules.forging.ForgeQuality grade = StorageGrade.DEFAULT;
    private final NonNullList<ItemStack> items;
    /** Items saved in slots this box no longer has (crates were bigger once); handed back on the next open. */
    private final java.util.List<ItemStack> overflow = new java.util.ArrayList<>();

    public StorageBoxBlockEntity(BlockPos pos, BlockState state) {
        super(StorageRegistry.STORAGE_BOX_BE.get(), pos, state);
        StorageBoxBlock b = state.getBlock() instanceof StorageBoxBlock box ? box : null;
        rows = b != null ? b.rows() : 1;
        open = b != null ? b.slots(grade) : rows * 9;
        items = NonNullList.withSize(rows * 9, ItemStack.EMPTY);
    }

    @Override
    public PartState parts() { return parts; }

    /** Wooden chests follow the server latch. Ammo crates lift when someone stands near. */
    @Override
    public float want(int part) {
        if (getBlockState().getBlock() instanceof PackChestBlock) return getBlockState().getValue(PackChestBlock.OPEN) ? 1 : 0;
        return level != null && level.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, NEAR, false) != null ? 1 : 0;
    }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    /**
     * A hand was in it (#3571): a lid dips, what hangs on a rack rattles, a crate thumps and a sack bulges. Hands only: a
     * hopper's trickle would keep it twitching.
     */
    void jog() {
        Block block = getBlockState().getBlock();
        if (block instanceof GearRackBlock || block instanceof PackChestBlock || getBlockState().is(StorageRegistry.AMMO_CRATE.get())) parts.pulse(this, LID);
        else if (level != null) Stir.at(level, worldPosition, block instanceof StorageBoxBlock b && b.crate() ? Stir.Kind.THUMP : Stir.Kind.BULGE);
    }

    @Override
    public java.util.List<Shown> shown() {
        if (getBlockState().getBlock() instanceof AmmoStoreBlock store) return store.shown(this);
        return faced() ? face() : java.util.List.of();
    }

    /** Slots that take items; the rest of the row is closed. */
    public int openSlots() { return open; }

    /** Its grade (#3436). */
    public com.cybersicilian.exile.rules.forging.ForgeQuality grade() { return grade; }

    /** Sets its grade: its open slots follow, and what no longer fits waits in the overflow for the next open. */
    public void setGrade(com.cybersicilian.exile.rules.forging.ForgeQuality g) {
        grade = g == null ? StorageGrade.DEFAULT : g;
        regrade();
        setChanged();
        BlockState st = getBlockState();
        if (level != null && !level.isClientSide() && st.hasProperty(GradedBoxBlock.GRADE) && st.getValue(GradedBoxBlock.GRADE) != grade.ordinal()) {
            level.setBlock(worldPosition, st.setValue(GradedBoxBlock.GRADE, grade.ordinal()), net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    private void regrade() {
        if (!(getBlockState().getBlock() instanceof StorageBoxBlock b) || !b.graded()) return;
        open = Math.min(b.slots(grade), items.size());
        for (int i = open; i < items.size(); i++) {
            if (items.get(i).isEmpty()) continue;
            overflow.add(items.get(i));
            items.set(i, ItemStack.EMPTY);
        }
    }

    private boolean graded() { return getBlockState().getBlock() instanceof StorageBoxBlock b && b.graded(); }

    /** Breaks into its item with its contents inside: the hide sack, or any Masterwork store. */
    public boolean carried() {
        return getBlockState().getBlock() instanceof StorageBoxBlock b && (b.carried() || b.graded() && StorageGrade.carried(grade));
    }

    private ItemStack measure = ItemStack.EMPTY;

    void setMeasure(ItemStack sample) {
        measure = sample.copy();
        setChanged();
    }

    boolean matchesMeasure(ItemStack held) {
        return !held.isEmpty() && ItemStack.isSameItemSameComponents(measure, held);
    }

    int measureCount() { return measure.getCount(); }

    private boolean rigged;

    /** A pack chest rigged with a tripwire hook: opening it sends a signal (#3437, in place of the trapped chest). */
    public boolean rigged() { return rigged; }

    void rig() { rigged = true; setChanged(); }

    /** A Superior or finer store shows what it holds most of on its front. */
    public boolean faced() { return graded() && StorageGrade.faced(grade); }

    /** The item it holds most of, one on each side as a label (the chest and barrel face one way: their front). */
    private java.util.List<Shown> face() {
        ItemStack most = ItemStack.EMPTY;
        java.util.Map<net.minecraft.world.item.Item, Integer> counts = new java.util.HashMap<>();
        int best = 0;
        for (ItemStack s : items) {
            if (s.isEmpty()) continue;
            int n = counts.merge(s.getItem(), s.getCount(), Integer::sum);
            if (n > best) { best = n; most = s; }
        }
        if (most.isEmpty()) return java.util.List.of();
        ItemStack one = most.copyWithCount(1);
        if (getBlockState().hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)) {
            return java.util.List.of(new Shown(one, 8, 7, -0.3f, 0, 0, 0, 0.4f));
        }
        return java.util.List.of(new Shown(one, 8, 8, -0.3f, 0, 0, 0, 0.4f), new Shown(one, 8, 8, 16.3f, 0, 180, 0, 0.4f),
                new Shown(one, -0.3f, 8, 8, 0, 90, 0, 0.4f), new Shown(one, 16.3f, 8, 8, 0, 270, 0, 0.4f));
    }

    // --- the grade on the item (#3436) -------------------------------------------------------------------------

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        Integer g = input.get(StorageGrade.GRADE.get());
        if (g != null) { grade = StorageGrade.at(g); regrade(); }
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (graded() && grade != StorageGrade.DEFAULT) components.set(StorageGrade.GRADE.get(), grade.ordinal());
    }

    java.util.List<ItemStack> overflow() { return overflow; }

    // --- Container ---------------------------------------------------------------------------------------------

    @Override
    public int getContainerSize() { return items.size(); }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) if (!s.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) { return items.get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack s = items.get(slot);
        if (s.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack out = s.split(amount);
        setChanged();
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack s = items.get(slot);
        items.set(slot, ItemStack.EMPTY);
        return s;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot >= open) return false;
        if (getBlockState().getBlock() instanceof com.cybersicilian.exile_core.homecraft.ServingBlock serving)
            return serving.accepts(stack);
        // A gear rack takes what its places show: a weapon or tool, or the armour piece for that height.
        if (getBlockState().getBlock() instanceof GearRackBlock rack) return rack.accepts(slot, stack);
        // An ammo store takes its tag and nothing else, placeable or not (CBC's shells are blocks).
        if (getBlockState().getBlock() instanceof StorageBoxBlock b && b.holds() != null) return stack.is(b.holds());
        // a barrel holds one kind of thing (#3437)
        if (getBlockState().getBlock() instanceof PackBarrelBlock) {
            for (int i = 0; i < open; i++) {
                ItemStack in = items.get(i);
                if (i != slot && !in.isEmpty() && !in.is(stack.getItem())) return false;
            }
        }
        return !StorageRules.refuses(this, stack);
    }

    /** A rack's place holds one piece of gear; a shelf's place a few bottles of one brew (the block says). */
    @Override
    public int getMaxStackSize() {
        return getBlockState().getBlock() instanceof StorageBoxBlock b ? Math.min(b.perSlot(), Container.super.getMaxStackSize())
                : Container.super.getMaxStackSize();
    }

    private boolean seen() { return getBlockState().getBlock() instanceof StorageBoxBlock b && (b.shown() || faced()
            || b instanceof PackChestBlock && getBlockState().getValue(PackChestBlock.OPEN)); }

    /** A rack or shelf shows what it holds, so its changes reach the clients that draw it. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide() && seen()) {
            if (getBlockState().getBlock() instanceof com.cybersicilian.exile_core.homecraft.ServingBlock serving
                    && !isEmpty()) serving.wake(level, worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        if (!seen()) return super.getUpdateTag(registries);
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return seen()
                ? net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this) : null;
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
        setChanged();
    }

    // --- MenuProvider ------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        if (!overflow.isEmpty()) {
            overflow.forEach(inv::placeItemBackInInventory);
            overflow.clear();
            setChanged();
        }
        return new ChestMenu(rows == 1 ? MenuType.GENERIC_9x1 : MenuType.GENERIC_9x2, id, inv, this, Math.min(rows, 2));
    }

    // --- saving ------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty()) continue;
            CompoundTag t = new CompoundTag();
            t.putByte("Slot", (byte) i);
            list.add(s.save(registries, t));
        }
        tag.put("Items", list);
        if (graded() && grade != StorageGrade.DEFAULT) tag.putInt(StorageGrade.KEY, grade.ordinal());
        if (rigged) tag.putBoolean("Rigged", true);
        if (!measure.isEmpty()) tag.put("BarrelMeasure", measure.save(registries));
        if (!overflow.isEmpty()) {
            ListTag extra = new ListTag();
            for (ItemStack s : overflow) extra.add(s.save(registries));
            tag.put("Overflow", extra);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        grade = tag.contains(StorageGrade.KEY) ? StorageGrade.at(tag.getInt(StorageGrade.KEY)) : StorageGrade.DEFAULT;
        rigged = tag.getBoolean("Rigged");
        measure = ItemStack.EMPTY;
        if (getBlockState().getBlock() instanceof PackBarrelBlock && tag.contains("BarrelMeasure", Tag.TAG_COMPOUND)) {
            ItemStack sample = ItemStack.parse(registries, tag.getCompound("BarrelMeasure")).orElse(ItemStack.EMPTY);
            if (sample.isStackable() && sample.getCount() <= sample.getMaxStackSize()) measure = sample;
        }
        if (getBlockState().getBlock() instanceof StorageBoxBlock b && b.graded()) open = Math.min(b.slots(grade), items.size());
        for (int i = 0; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            int slot = t.getByte("Slot") & 255;
            ItemStack stack = ItemStack.parse(registries, t).orElse(ItemStack.EMPTY);
            if (slot < items.size()) items.set(slot, stack);
            else if (!stack.isEmpty()) overflow.add(stack);
        }
        ListTag extra = tag.getList("Overflow", Tag.TAG_COMPOUND);
        for (int i = 0; i < extra.size(); i++) ItemStack.parse(registries, extra.getCompound(i)).ifPresent(overflow::add);
    }
}
