package com.cybersicilian.exile_core.food.larder;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Let's Do Vinery's fermentation barrel on the cellar's board (#2731). Its clock is its {@code fermentationTime} of
 * {@code totalFermentationTime} (else its screen's data); a finished wine lands in its output slot, as
 * {@code VineryBarrelMixin} reads it, and that bottle is what the row shows.
 */
final class VineryBarrel extends Ferment {
    /** Where a finished wine lands (as {@code VineryBarrelMixin}). */
    static final int OUTPUT_SLOT = 5;

    VineryBarrel() {
        super("vinery", "fermentation_barrel", List.of("fermentationTime", "fermentTime"),
                List.of("totalFermentationTime", "maxFermentationTime", "fermentationTimeTotal"));
    }

    @Override
    ItemStack brewing(ServerLevel level, BlockEntity be) {
        return be instanceof Container barrel && barrel.getContainerSize() > OUTPUT_SLOT
                ? barrel.getItem(OUTPUT_SLOT).copyWithCount(1) : ItemStack.EMPTY;
    }
}
