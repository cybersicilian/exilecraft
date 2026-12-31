package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.networking.IGrid;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.parts.PartThresholdExportBus", remap = false)
public abstract class ThresholdExportMixin {
    @Shadow protected abstract boolean checkAmount(GenericStack stack, IStorageService storage);

    @ModifyExpressionValue(method = "doBusWork", at = @At(value = "INVOKE",
            target = "Lappeng/util/ConfigInventory;getStack(I)Lappeng/api/stacks/GenericStack;"))
    private GenericStack exile$resolve(GenericStack stack, IGrid grid) {
        if (stack == null || !NetworkRules.configured(stack.what())) return stack;
        IStorageService storage = grid.getStorageService();
        AEKey key = NetworkRules.stock(storage, stack.what(),
                candidate -> checkAmount(new GenericStack(candidate, stack.amount()), storage));
        return key == null ? null : new GenericStack(key, stack.amount());
    }
}
