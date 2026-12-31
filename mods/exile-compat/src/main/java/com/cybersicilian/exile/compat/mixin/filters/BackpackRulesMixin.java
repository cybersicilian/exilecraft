package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only explicit ghost samples. Match Contents and Match Inventory compare actual cargo. */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.upgrades.FilterLogic", remap = false)
public abstract class BackpackRulesMixin {
    @Inject(method = "lambda$matchesFilter$1", at = @At("HEAD"), cancellable = true)
    private void exile$allow(ItemStack candidate, Integer slot, ItemStack sample, CallbackInfoReturnable<Boolean> result) {
        if (ItemRules.configured(sample)) result.setReturnValue(ItemRules.matches(sample, candidate));
    }

    @Inject(method = "lambda$matchesFilter$4", at = @At("HEAD"), cancellable = true)
    private void exile$deny(ItemStack candidate, Integer slot, ItemStack sample, CallbackInfoReturnable<Boolean> result) {
        if (ItemRules.configured(sample)) result.setReturnValue(!ItemRules.matches(sample, candidate));
    }
}
