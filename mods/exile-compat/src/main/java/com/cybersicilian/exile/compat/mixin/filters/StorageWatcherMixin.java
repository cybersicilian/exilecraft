package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.NetworkRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Receiving a copy of the programmed sample must not replace the whole total with that one key's amount. */
@Pseudo
@Mixin(targets = {"appeng.parts.automation.StorageLevelEmitterPart$1",
        "com.glodblock.github.extendedae.common.parts.PartThresholdLevelEmitter$1"}, remap = false)
public abstract class StorageWatcherMixin {
    @WrapOperation(method = "onStackChange", at = @At(value = "INVOKE", target = "Ljava/lang/Object;equals(Ljava/lang/Object;)Z"))
    private boolean exile$direct(Object changed, Object configured, Operation<Boolean> original) {
        return !(configured instanceof appeng.api.stacks.AEKey key && NetworkRules.configured(key))
                && original.call(changed, configured);
    }
}
