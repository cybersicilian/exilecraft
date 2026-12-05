package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Picking an offer in a trade window fills its coin price from the purse ({@link Purse}) before vanilla looks in
 * the inventory, so paying in coins needs no coins in a slot. Server side only; what isn't spent goes back to the
 * inventory when the window closes, and from there into the purse.
 */
@Mixin(MerchantMenu.class)
abstract class MerchantPurseMixin {
    @Shadow @Final private MerchantContainer tradeContainer;

    @Inject(method = "moveFromInventoryToPaymentSlot", at = @At("HEAD"))
    private void exile$payFromPurse(int paymentSlot, ItemCost cost, CallbackInfo ci) {
        MerchantMenu self = (MerchantMenu) (Object) this;
        if (self.slots.size() <= 3 || !(self.slots.get(3).container instanceof Inventory inv)
                || !(inv.player instanceof ServerPlayer player)) return;
        ItemStack want = cost.itemStack();
        long each = Purse.value(want);
        if (each == 0) return;
        ItemStack in = tradeContainer.getItem(paymentSlot);
        if (!in.isEmpty() && !ItemStack.isSameItemSameComponents(in, want)) return;
        int need = Math.min(cost.count(), want.getMaxStackSize()) - in.getCount();
        int n = (int) Math.min(need, Purse.spendable(player) / each);   // creative: free (Purse#free)
        if (n <= 0 || !Purse.take(player, n * each)) return;
        if (in.isEmpty()) tradeContainer.setItem(paymentSlot, want.copyWithCount(n));
        else in.grow(n);
    }
}
