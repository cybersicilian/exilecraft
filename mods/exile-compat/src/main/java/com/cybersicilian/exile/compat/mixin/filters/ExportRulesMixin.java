package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.behaviors.StackTransferContext;
import appeng.api.stacks.AEKey;
import appeng.parts.automation.ExportBusPart;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ExportBusPart.class, remap = false)
public abstract class ExportRulesMixin {
    @ModifyExpressionValue(method = "doBusWork", at = @At(value = "INVOKE",
            target = "Lappeng/util/ConfigInventory;getKey(I)Lappeng/api/stacks/AEKey;"))
    private AEKey exile$resolve(AEKey key, IGrid grid, @Share("rule") LocalBooleanRef rule) {
        rule.set(NetworkRules.configured(key));
        return rule.get() ? NetworkRules.stock(grid.getStorageService(), key, candidate -> true) : key;
    }

    // A second fuzzy lookup could substitute a component variant the rule explicitly rejected.
    @ModifyExpressionValue(method = "doBusWork", at = @At(value = "INVOKE",
            target = "Lappeng/parts/automation/ExportBusPart;isUpgradedWith(Lnet/minecraft/world/level/ItemLike;)Z"))
    private boolean exile$exact(boolean fuzzy, @Share("rule") LocalBooleanRef rule) {
        return fuzzy && !rule.get();
    }

    @Inject(method = "attemptCrafting", at = @At("HEAD"), cancellable = true)
    private void exile$stockOnly(StackTransferContext context, ICraftingService service, int slot, AEKey key, CallbackInfo ci) {
        if (NetworkRules.configured(((ExportBusPart) (Object) this).getConfig().getKey(slot))) ci.cancel();
    }
}
