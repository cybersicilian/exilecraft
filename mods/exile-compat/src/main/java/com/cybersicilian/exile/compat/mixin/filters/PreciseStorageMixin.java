package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import java.util.List;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.parts.PartPreciseStorageBus$PreciseFilter", remap = false)
public abstract class PreciseStorageMixin {
    @Shadow @Final private KeyCounter filter;

    @Unique private List<NetworkRules.Entry> exile$rules;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void exile$prepare(CallbackInfo ci) {
        exile$rules = NetworkRules.entries(filter);
    }

    @Inject(method = "isListed", at = @At("RETURN"), cancellable = true)
    private void exile$listed(AEKey key, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() || NetworkRules.configured(key))
            result.setReturnValue(NetworkRules.limit(exile$rules, key) > 0);
    }

    @Inject(method = "getAmount", at = @At("RETURN"), cancellable = true)
    private void exile$amount(AEKey key, CallbackInfoReturnable<Long> result) {
        if (result.getReturnValueJ() <= 0 || NetworkRules.configured(key))
            result.setReturnValue(NetworkRules.limit(exile$rules, key));
    }
}
