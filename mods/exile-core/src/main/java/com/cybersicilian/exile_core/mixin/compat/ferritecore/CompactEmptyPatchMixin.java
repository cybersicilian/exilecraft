package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import net.minecraft.core.component.PatchedDataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Copy-on-write from the canonical empty patch needs a new mutable map but no per-map empty arrays. */
@Mixin(PatchedDataComponentMap.class)
abstract class CompactEmptyPatchMixin {
    @WrapOperation(method = "ensureMapOwnership", require = 0, allow = 1,
            at = @At(value = "NEW", remap = false,
                    target = "(Lit/unimi/dsi/fastutil/objects/Reference2ObjectMap;)"
                            + "Lit/unimi/dsi/fastutil/objects/Reference2ObjectArrayMap;"))
    private <K, V> Reference2ObjectArrayMap<K, V> exile$copyPatch(Reference2ObjectMap<K, V> source,
            Operation<Reference2ObjectArrayMap<K, V>> original) {
        if (source == Reference2ObjectMaps.<K, V>emptyMap())
            return new Reference2ObjectArrayMap<>();
        return original.call(source);
    }
}
