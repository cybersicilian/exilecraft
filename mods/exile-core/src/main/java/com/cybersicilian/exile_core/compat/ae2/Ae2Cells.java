package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The chest rule on AE2's storage cells (#950, design bible: Storage; ledger
 * {@code mechanic:ae2_blocks_only_in_resonium_cells}): only the Resonium cell holds placeable blocks. A cell in
 * {@code #exile_core:storage/holds_blocks} (the 4k item cell and the 4k portable cell, whose component takes
 * Resonium salts) takes them; every other basic cell refuses what {@link StorageRules#refusedInItemStorage} refuses,
 * so seeds, string and redstone still go anywhere. {@code BasicCellRefusesBlocksMixin} asks here before a cell's
 * insert, which every path into a cell takes (drives, ME chests, portable cells, the annihilation plane, the IO port).
 * MEGA's bulk cell has its own inventory and is untouched. Only loaded when AE2 is.
 */
public final class Ae2Cells {
    /** Cells that take placeable blocks: the Resonium cells. A tag, so the pack can move it. */
    public static final TagKey<Item> HOLDS_BLOCKS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "storage/holds_blocks"));

    private Ae2Cells() {}

    /** True when {@code cell} must turn {@code what} away: a placeable block offered to a cell that isn't Resonium. */
    public static boolean refuses(ItemStack cell, AEKey what) {
        return what instanceof AEItemKey key && !cell.is(HOLDS_BLOCKS)
                && StorageRules.refusedInItemStorage(key.getReadOnlyStack());
    }
}
