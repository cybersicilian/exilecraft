package com.cybersicilian.exile.compat.mixin.numismatics;

import dev.ithundxr.createnumismatics.content.coins.SlotDiscreteCoinBag;
import dev.ithundxr.createnumismatics.content.coins.SlotOutputMergingCoinBag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The coin slots of Numismatics' screens (a Vendor's or Depositor's till, the Bank Terminal's withdrawal row) would
 * hand out its own coins; here they show nothing and give nothing (#507). Money leaves an account through a card, a
 * Vendor buying from you, or the Town Ledger itself.
 */
@Mixin(value = {SlotOutputMergingCoinBag.class, SlotDiscreteCoinBag.class}, remap = false)
abstract class CoinBagSlotMixin {
    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void exile_compat$noCoin(CallbackInfoReturnable<ItemStack> cir) {
        cir.setReturnValue(ItemStack.EMPTY);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void exile_compat$noPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void exile_compat$noRemove(int amount, CallbackInfoReturnable<ItemStack> cir) {
        cir.setReturnValue(ItemStack.EMPTY);
    }
}
