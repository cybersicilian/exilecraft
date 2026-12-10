package com.cybersicilian.exile_core.mixin.compat.pack;

import com.cybersicilian.exile_core.compat.pack.PlacedPacks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A placed backpack refuses placeable blocks like a chest (#2647, {@link PlacedPacks}). Both item checks: menus ask
 * with the player, hoppers, pipes and upgrades without one. A worn backpack's handler is never marked, so it carries
 * blocks as before.
 */
@Mixin(value = InventoryHandler.class, remap = false)
abstract class PlacedBackpackItemsOnlyMixin {
    @Inject(method = "isItemValid(ILnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$itemsOnlyByPlayer(int slot, ItemStack stack, Player player, CallbackInfoReturnable<Boolean> ci) {
        if (PlacedPacks.refuses((InventoryHandler) (Object) this, stack)) ci.setReturnValue(false);
    }

    @Inject(method = "isItemValid(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$itemsOnly(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> ci) {
        if (PlacedPacks.refuses((InventoryHandler) (Object) this, stack)) ci.setReturnValue(false);
    }
}
