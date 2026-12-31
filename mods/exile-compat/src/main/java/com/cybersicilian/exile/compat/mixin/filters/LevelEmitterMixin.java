package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.networking.IStackWatcher;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Both emitters share AE's watcher protocol. Leave crafting requests and threshold hysteresis to the part. */
@Pseudo
@Mixin(targets = {"appeng.parts.automation.StorageLevelEmitterPart",
        "com.glodblock.github.extendedae.common.parts.PartThresholdLevelEmitter"}, remap = false)
public abstract class LevelEmitterMixin {
    @Shadow private AEKey getConfiguredKey() { throw new AssertionError(); }

    // The first registration watches crafting. The second watches stored items.
    @WrapOperation(method = "configureWatchers", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/IStackWatcher;add(Lappeng/api/stacks/AEKey;)V", ordinal = 1))
    private void exile$watchStock(IStackWatcher watcher, AEKey key, Operation<Void> original) {
        if (NetworkRules.configured(key)) watcher.setWatchAll(true);
        else original.call(watcher, key);
    }

    @ModifyExpressionValue(method = "updateReportingValue", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/storage/IStorageService;getCachedInventory()Lappeng/api/stacks/KeyCounter;"))
    private KeyCounter exile$count(KeyCounter stock) {
        return NetworkRules.reading(stock, getConfiguredKey());
    }
}
