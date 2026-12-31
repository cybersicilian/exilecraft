package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.networking.IStackWatcher;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.parts.reporting.AbstractMonitorPart;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AbstractMonitorPart.class, remap = false)
public abstract class MonitorRulesMixin {
    @WrapOperation(method = "configureWatchers", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/IStackWatcher;add(Lappeng/api/stacks/AEKey;)V", ordinal = 0))
    private void exile$watch(IStackWatcher watcher, AEKey key, Operation<Void> original) {
        if (NetworkRules.configured(key)) watcher.setWatchAll(true);
        else original.call(watcher, key);
    }

    @WrapOperation(method = "updateReportingValue", at = @At(value = "INVOKE",
            target = "Lappeng/api/stacks/KeyCounter;get(Lappeng/api/stacks/AEKey;)J"))
    private long exile$total(KeyCounter stock, AEKey key, Operation<Long> original) {
        return NetworkRules.configured(key) ? NetworkRules.total(stock, key) : original.call(stock, key);
    }
}
