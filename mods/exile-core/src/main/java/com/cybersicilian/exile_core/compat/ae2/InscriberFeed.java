package com.cybersicilian.exile_core.compat.ae2;

import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.misc.InscriberRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Optional AE2 adapter. Only load the three empty inputs of a matching, real inscriber. */
public final class InscriberFeed {
    private InscriberFeed() {}

    public static boolean load(ServerLevel level, BlockPos pos, ItemStack top, ItemStack bottom, ItemStack middle) {
        return ModList.get().isLoaded("ae2") && Adapter.load(level, pos, top, bottom, middle);
    }

    private static final class Adapter {
        static boolean load(ServerLevel level, BlockPos pos, ItemStack top, ItemStack bottom, ItemStack middle) {
            if (!(level.getBlockEntity(pos) instanceof InscriberBlockEntity inscriber) || inscriber.isRemoved()) return false;
            var inv = inscriber.getInternalInventory();
            if (!inv.isEmpty() || InscriberRecipes.findRecipe(level, middle, top, bottom, true) == null) return false;
            inv.setItemDirect(0, top);
            inv.setItemDirect(1, bottom);
            inv.setItemDirect(2, middle);
            return true;
        }
    }
}
