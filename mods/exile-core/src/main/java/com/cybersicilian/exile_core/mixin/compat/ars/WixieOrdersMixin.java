package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.storage.PackChestBlock;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A sample on a pack chest orders one batch whenever that chest is empty.
 * Keep the ordinary pedestal rotation and let the worker collect the physical drops. */
@Mixin(value = WixieCauldronTile.class, remap = false)
abstract class WixieOrdersMixin {
    @Redirect(method = "rotateCraft", at = @At(value = "FIELD",
            target = "Lcom/hollingsworth/arsnouveau/common/block/tile/ArcanePedestalTile;hasSignal:Z"))
    private boolean exile$stocked(ArcanePedestalTile pedestal) {
        if (pedestal.hasSignal) return true;
        var level = pedestal.getLevel();
        var chest = pedestal.getBlockPos().below();
        if (level == null || !(level.getBlockState(chest).getBlock() instanceof PackChestBlock)) return false;
        if (!(level.getBlockEntity(chest) instanceof Container output) || !output.isEmpty()) return true;
        var product = pedestal.getStack();
        var pickup = new AABB(((WixieCauldronTile) (Object) this).getBlockPos()).inflate(3);
        return !level.getEntitiesOfClass(ItemEntity.class, pickup,
                e -> ItemStack.isSameItemSameComponents(product, e.getItem())).isEmpty()
                || !level.getEntitiesOfClass(Starbuncle.class, pickup,
                e -> ItemStack.isSameItemSameComponents(product, e.getHeldStack())).isEmpty();
    }
}
