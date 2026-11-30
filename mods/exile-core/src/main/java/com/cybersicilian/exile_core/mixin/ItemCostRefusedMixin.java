package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A trader takes no coin the purse refuses ({@link Purse#refuse}: Exile Commons' forged coins). A trade's price
 * ignores components, so a forged coin is otherwise as good as a real one in a payment slot (#506). Every merchant
 * check goes through here: a payment that satisfies an offer, filling the slots from the inventory, the shop's
 * "can afford" count.
 */
@Mixin(ItemCost.class)
abstract class ItemCostRefusedMixin {
    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void exile$refused(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Purse.refuses(stack)) cir.setReturnValue(false);
    }
}
