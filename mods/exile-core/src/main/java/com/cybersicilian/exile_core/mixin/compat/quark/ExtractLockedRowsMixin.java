package com.cybersicilian.exile_core.mixin.compat.quark;

import com.cybersicilian.exile_core.storage.InventoryLock;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Quark's Extract button (Easy Transferring, the chest's quick extract) fills your inventory through its own
 * {@code PlayerInvWrapper}, slot by slot, past {@code storage/InventoryLockMixin}. The wrapper's slots are the
 * inventory's own indices (0-35), so a locked slot takes nothing and the stack stays in the chest. Quark 4.1-489.
 */
@Mixin(targets = "org.violetmoon.quark.base.handler.InventoryTransferHandler$PlayerInvWrapper", remap = false)
abstract class ExtractLockedRowsMixin {
    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void exile$lockedTakesNothing(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> ci) {
        if (((InvWrapper) (Object) this).getInv() instanceof Inventory inv && InventoryLock.isLocked(inv.player, slot)) {
            ci.setReturnValue(stack);
        }
    }
}
