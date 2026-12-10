package com.cybersicilian.exile_core.storage;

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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A basket's, sack's, crate's or gear rack's contents: a row of nine of which only {@link #openSlots()} take items (see {@link StorageRules}). */
public final class StorageBoxBlockEntity extends BlockEntity implements KeepsState, Container, MenuProvider, ItemsOnly, Moves, Shows {
    /** An ammo crate's lid. */
    public static final int LID = 0;
    /** Lifts when someone comes this near (blocks). */
    private static final double NEAR = 3;
    @Override
    public java.util.Set<String> spilledKeys() {
        return getBlockState().getBlock() instanceof StorageBoxBlock b && b.carried() ? java.util.Set.of("Overflow") : java.util.Set.of("Items", "Overflow");
    }

    private final PartState parts = new PartState(1);
    private final int rows;
    private final int open;
    private final NonNullList<ItemStack> items;
    /** Items saved in slots this box no longer has (crates were bigger once); handed back on the next open. */
    private final java.util.List<ItemStack> overflow = new java.util.ArrayList<>();

    public StorageBoxBlockEntity(BlockPos pos, BlockState state) {
        super(StorageRegistry.STORAGE_BOX_BE.get(), pos, state);
        StorageBoxBlock b = state.getBlock() instanceof StorageBoxBlock box ? box : null;
        rows = b != null ? b.rows() : 1;
        open = b != null ? b.slots() : rows * 9;
        items = NonNullList.withSize(rows * 9, ItemStack.EMPTY);
    }

    @Override
    public PartState parts() { return parts; }

    /** An ammo crate's lid lifts while someone stands near (on the client, which draws it). */
    @Override
    public float want(int part) {
        return level != null && level.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, NEAR, false) != null ? 1 : 0;
    }

    @Override
    public java.util.List<Shown> shown() {
        return getBlockState().getBlock() instanceof AmmoStoreBlock store ? store.shown(this) : java.util.List.of();
    }

    /** Slots that take items; the rest of the row is closed. */
    public int openSlots() { return open; }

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
        // A gear rack takes what its places show: a weapon or tool, or the armour piece for that height.
        if (getBlockState().getBlock() instanceof GearRackBlock rack) return rack.accepts(slot, stack);
        // An ammo store takes its tag and nothing else, placeable or not (CBC's shells are blocks).
        if (getBlockState().getBlock() instanceof StorageBoxBlock b && b.holds() != null) return stack.is(b.holds());
        return !StorageRules.refuses(this, stack);
    }

    /** A rack's place holds one piece of gear; a shelf's place a few bottles of one brew (the block says). */
    @Override
    public int getMaxStackSize() {
        return getBlockState().getBlock() instanceof StorageBoxBlock b ? Math.min(b.perSlot(), Container.super.getMaxStackSize())
                : Container.super.getMaxStackSize();
    }

    private boolean seen() { return getBlockState().getBlock() instanceof StorageBoxBlock b && b.shown(); }

    /** A rack or shelf shows what it holds, so its changes reach the clients that draw it. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide() && seen()) {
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
        if (!overflow.isEmpty()) {
            ListTag extra = new ListTag();
            for (ItemStack s : overflow) extra.add(s.save(registries));
            tag.put("Overflow", extra);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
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
