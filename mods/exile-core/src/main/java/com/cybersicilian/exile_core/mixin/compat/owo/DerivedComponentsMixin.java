package com.cybersicilian.exile_core.mixin.compat.owo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** owo 0.12.15.6 owns an unexposed second patch per stack. Keep the wrapper and every derivation. */
@Pseudo
@Mixin(targets = "io.wispforest.owo.ext.DerivedComponentMap", remap = false)
abstract class DerivedComponentsMixin {
    @Shadow @Final private DataComponentMap base;
    @Shadow @Final @Mutable private PatchedDataComponentMap delegate;

    @WrapOperation(method = "<init>", require = 1, allow = 1, at = @At(value = "NEW",
            target = "(Lnet/minecraft/core/component/DataComponentMap;)Lnet/minecraft/core/component/PatchedDataComponentMap;"))
    private PatchedDataComponentMap exile$defer(DataComponentMap prototype, Operation<PatchedDataComponentMap> original) {
        return null;
    }

    // derive clears the previous patch before the item callback, then applies its result.
    // Once materialized, keep the same private map and all subsequent restore calls.
    @Redirect(method = "derive", require = 2, allow = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/component/PatchedDataComponentMap;restorePatch(Lnet/minecraft/core/component/DataComponentPatch;)V"))
    private void exile$restore(PatchedDataComponentMap current, DataComponentPatch patch) {
        if (current != null) {
            current.restorePatch(patch);
        } else if (patch != DataComponentPatch.EMPTY) {
            var first = new PatchedDataComponentMap(base);
            first.restorePatch(patch);
            delegate = first;
        }
    }

    @Redirect(method = "get", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/component/PatchedDataComponentMap;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private <T> T exile$get(PatchedDataComponentMap current, DataComponentType<? extends T> type) {
        return current == null ? base.get(type) : current.get(type);
    }

    @Redirect(method = "keySet", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/component/PatchedDataComponentMap;keySet()Ljava/util/Set;"))
    private Set<DataComponentType<?>> exile$keys(PatchedDataComponentMap current) {
        return current == null ? base.keySet() : current.keySet();
    }
}
