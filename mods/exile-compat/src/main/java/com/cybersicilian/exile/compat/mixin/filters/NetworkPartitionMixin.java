package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"appeng.util.prioritylist.PrecisePriorityList", "appeng.util.prioritylist.FuzzyPriorityList"}, remap = false)
public abstract class NetworkPartitionMixin {
    @Shadow @Final private KeyCounter list;
    @Unique private List<NetworkRules.Entry> exile$rules;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void exile$prepare(CallbackInfo ci) {
        exile$rules = NetworkRules.entries(list);
    }

    @Inject(method = "isListed", at = @At("RETURN"), cancellable = true)
    private void exile$matches(AEKey key, CallbackInfoReturnable<Boolean> result) {
        if (exile$rules.isEmpty()) return;
        if (!result.getReturnValueZ() || NetworkRules.configured(key))
            result.setReturnValue(NetworkRules.limit(exile$rules, key) > 0);
    }
}
