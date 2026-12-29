package com.cybersicilian.exile_core.mixin.storage;

import com.cybersicilian.exile_core.storage.InventoryLock;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pickup and every {@code Inventory.add} skip locked rows (design bible: Inventory; exile-rules Inventory). */
@Mixin(Inventory.class)
abstract class InventoryLockMixin {
    private Inventory exile$self() { return (Inventory) (Object) this; }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void exile$freeSlot(CallbackInfoReturnable<Integer> ci) {
        Inventory inv = exile$self();
        if (!InventoryLock.active(inv.player)) return;
        int rows = 0;
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == com.cybersicilian.exile.rules.Inventory.MAIN_START) rows = InventoryLock.rows(inv.player);
            if (inv.items.get(i).isEmpty() && com.cybersicilian.exile.rules.Inventory.isOpen(i, rows)) {
                ci.setReturnValue(i);
                return;
            }
        }
        ci.setReturnValue(-1);
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
    private void exile$slotWithSpace(ItemStack stack, CallbackInfoReturnable<Integer> ci) {
        Inventory inv = exile$self();
        if (!InventoryLock.active(inv.player)) return;
        if (exile$fits(inv.getItem(inv.selected), stack)) {
            ci.setReturnValue(inv.selected);
            return;
        }
        if (exile$fits(inv.getItem(Inventory.SLOT_OFFHAND), stack)) {
            ci.setReturnValue(Inventory.SLOT_OFFHAND);
            return;
        }
        int rows = 0;
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == com.cybersicilian.exile.rules.Inventory.MAIN_START) rows = InventoryLock.rows(inv.player);
            if (com.cybersicilian.exile.rules.Inventory.isOpen(i, rows) && exile$fits(inv.items.get(i), stack)) {
                ci.setReturnValue(i);
                return;
            }
        }
        ci.setReturnValue(-1);
    }

    private static boolean exile$fits(ItemStack have, ItemStack add) {
        return !have.isEmpty() && ItemStack.isSameItemSameComponents(have, add) && have.isStackable()
                && have.getCount() < have.getMaxStackSize();
    }
}
