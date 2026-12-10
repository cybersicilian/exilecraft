package com.cybersicilian.exile_core.food.larder;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Let's Do Vinery's fermentation barrel on the cellar's board (#2731). Its clock is its {@code fermentationTime}, an
 * int field counting up, of a whole that is no field: Vinery reads it from its config
 * ({@code PlatformHelper.getTotalFermentationTime()}), and the barrel's screen data hands it on as slot 1 after the
 * time in slot 0, so the whole comes from there (read off Vinery 1.5.6's class, #2739). A finished wine lands in its
 * output slot ({@code OUTPUT_SLOT_GENERAL}), as {@code VineryBarrelMixin} reads it, and that bottle is what the row
 * shows.
 */
final class VineryBarrel extends Ferment {
    /** Where a finished wine lands: Vinery's {@code OUTPUT_SLOT_GENERAL} (as {@code VineryBarrelMixin}). */
    static final int OUTPUT_SLOT = 5;

    VineryBarrel() {
        super("vinery", "fermentation_barrel", List.of("fermentationTime"), List.of());
    }

    @Override
    ItemStack brewing(ServerLevel level, BlockEntity be) {
        return be instanceof Container barrel && barrel.getContainerSize() > OUTPUT_SLOT
                ? barrel.getItem(OUTPUT_SLOT).copyWithCount(1) : ItemStack.EMPTY;
    }
}
