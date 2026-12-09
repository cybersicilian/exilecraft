package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One row's dye slot in the inventory menu: a plain dye or a wearable dye, one, never used up. */
public final class DyeSlot extends Slot {
    private final Place row;
    private final boolean active;

    public DyeSlot(VanityContainer container, Place row, int x, int y, boolean active) {
        super(container, VanityItems.dyeIndex(row), x, y);
        this.row = row;
        this.active = active;
    }

    public Place row() { return row; }

    @Override public boolean isActive() { return active && !((VanityContainer) container).barred(row); }

    @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(getContainerSlot(), stack); }

    @Override public int getMaxStackSize() { return 1; }

    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() { return Pair.of(InventoryMenu.BLOCK_ATLAS, Dyes.EMPTY_DYE_SLOT); }
}
