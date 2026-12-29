package com.cybersicilian.exile_core.mixin.compat.inventory;

import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.storage.StorageRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Filter the main and hotbar searches, keeping Stack Refill's order, selected slot and bucket rules. */
@Pseudo
@Mixin(targets = "com.serilum.stackrefill_common_neoforge.events.RefillEvent", remap = false)
abstract class RefillSlotMixin {
    @WrapOperation(method = "findRefillSlot", require = 2, allow = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack exile$refill(Inventory inv, int slot, Operation<ItemStack> read,
                                         Player player, ItemStack used) {
        ItemStack next = read.call(inv, slot);
        return StorageRules.sameRefill(used, next) && !InventoryLock.isLocked(player, slot) ? next : ItemStack.EMPTY;
    }
}
