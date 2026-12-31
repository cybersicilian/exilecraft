package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.FilterMode;
import com.cybersicilian.exile.compat.filters.ItemRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Select real buffer stock. Never change the comparison used by vendors for literal merchandise. */
@Pseudo
@Mixin(targets = "dev.ithundxr.createnumismatics.content.salepoint.states.ItemSalepointState", remap = false)
public abstract class SalepointRulesMixin {
    @Inject(method = "canChangeFilterTo(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$sample(ItemStack sample, CallbackInfoReturnable<Boolean> result) {
        if (FilterMode.supported(sample) && ItemRules.configured(sample))
            result.setReturnValue(sample.getCount() <= sample.getMaxStackSize());
    }

    @WrapOperation(method = {"filterMatches(Lnet/minecraft/world/item/ItemStack;)Z", "cleanBuffer",
            "hasBufferItemsForPurchase", "removeBufferItemsForPurchase"}, at = @At(value = "INVOKE",
            target = "Ldev/ithundxr/createnumismatics/content/vendor/VendorBlockEntity;matchesFilterItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean exile$stock(ItemStack sample, ItemStack stock, Operation<Boolean> original) {
        return FilterMode.supported(sample) && ItemRules.configured(sample)
                ? ItemRules.matches(sample, stock) : original.call(sample, stock);
    }
}
