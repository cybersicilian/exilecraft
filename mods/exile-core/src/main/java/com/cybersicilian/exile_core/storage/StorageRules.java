package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The chest rule (design bible: Storage): item containers hold only items you can't place. A placeable block is a
 * {@link BlockItem} that is not an {@link ItemNameBlockItem} (seeds, carrots, potatoes, string and redstone are items
 * first) and not in {@code #exile_core:storable_blocks}. Which containers are items-only: blocks in
 * {@code #exile_core:items_only} (chests, barrels, shulker boxes, our baskets and crates), double chests, the ender
 * chest, and anything implementing {@link ItemsOnly}. Mods' own containers join by tag; backpacks and AE2 cells need
 * their own hooks and call {@link #refusedInItemStorage(ItemStack)}.
 */
public final class StorageRules {
    /** Item containers that refuse placeable blocks; also what {@code StockpileAccess} reads as item storage. */
    public static final TagKey<Block> ITEMS_ONLY =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "items_only"));
    /** Placeable items that item containers still take (saplings, flowers, torches, signs...). */
    public static final TagKey<Item> STORABLE_BLOCKS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "storable_blocks"));

    private StorageRules() {}

    /** Whether the stack is a block that belongs in a stockpile rather than a container. */
    public static boolean isPlaceable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item instanceof BlockItem && !(item instanceof ItemNameBlockItem) && !stack.is(STORABLE_BLOCKS);
    }

    /** For other mods' hooks (backpacks, cells): true when an items-only store must refuse this stack. */
    public static boolean refusedInItemStorage(ItemStack stack) {
        return StorageConfig.itemsOnly() && isPlaceable(stack);
    }

    /** Whether the container is items-only (ignores the config switch). */
    public static boolean isItemsOnly(Container c) {
        if (c instanceof ItemsOnly) return true;
        if (c instanceof BlockEntity be) return be.getBlockState().is(ITEMS_ONLY);
        return c instanceof PlayerEnderChestContainer;
    }

    /** The chest and barrel {@code canPlaceItem} hooks: false when the rule refuses the stack here. */
    public static boolean refuses(Container c, ItemStack stack) {
        return StorageConfig.itemsOnly() && isPlaceable(stack) && isItemsOnly(c)
                || com.cybersicilian.exile_core.house.ChestSeats.refuses(c, stack);
    }

    /** A replacement can differ in wear, but must keep the selected seed line, name and other properties. */
    public static boolean sameRefill(ItemStack used, ItemStack next) {
        if (used.isEmpty() || next.isEmpty() || !ItemStack.isSameItem(used, next)) return false;
        if (ItemStack.isSameItemSameComponents(used, next)) return true;
        if (!used.isDamageableItem() || !next.isDamageableItem()) return false;
        ItemStack copy = next.copy();
        copy.set(net.minecraft.core.component.DataComponents.DAMAGE, used.getDamageValue());
        return ItemStack.isSameItemSameComponents(used, copy);
    }

    /** Inventory slots in other menus may stay active even when the player has not opened the row. */
    public static boolean lockedRow(Slot slot) {
        return slot.container instanceof Inventory inv && InventoryLock.isLocked(inv.player, slot.getContainerSlot());
    }

    /** The {@code Slot.mayPlace} hook: locked inventory rows, and blocks offered to an items-only container. */
    public static boolean slotRefuses(Slot slot, ItemStack stack) {
        Container c = slot.container;
        if (c instanceof Inventory) return lockedRow(slot);
        if (c instanceof StorageBoxBlockEntity box) return !box.canPlaceItem(slot.getContainerSlot(), stack);
        // A Work Crate takes blocks too, but only while it stands against a station (docs/station-work.md).
        if (c instanceof com.cybersicilian.exile_core.work.WorkCrateBlockEntity crate) return !crate.canPlaceItem(slot.getContainerSlot(), stack);
        // Route item reservations through the same physical half as a hopper or a sort.
        if (c instanceof CompoundContainer || c instanceof net.minecraft.world.level.block.entity.ChestBlockEntity)
            return !c.canPlaceItem(slot.getContainerSlot(), stack);
        if (!StorageConfig.itemsOnly() || !isPlaceable(stack)) return false;
        return isItemsOnly(c);
    }
}
