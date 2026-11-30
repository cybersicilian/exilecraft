package com.cybersicilian.exile_wilderness.world.atlas;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** The atlas a player carries: the one in its Curios slot if Curios is here, else the first in the inventory. */
public final class AtlasFinder {
    private static final boolean CURIOS = ModList.get() != null && ModList.get().isLoaded("curios");

    private AtlasFinder() {
    }

    public static ItemStack find(Player player) {
        if (CURIOS) {
            ItemStack slotted = AtlasCurios.find(player);
            if (!slotted.isEmpty()) {
                return slotted;
            }
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof AtlasItem) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }
}
