package com.cybersicilian.exile_core.mixin.compat.carryon;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carry On 2.2.6 converts the same registry keys to text again for every wildcard. Reuse each
 * immutable key's name within this scan only. Keep its matching, tag handling and insertion order.
 */
@Pseudo
@Mixin(targets = "tschipp.carryon.common.config.ListHandler", remap = false)
abstract class CompactRegistryNamesMixin {
    @Inject(method = "addWithWildcards", at = @At("HEAD"), require = 0, allow = 1)
    private static void exile$prepareNames(List<String> rules, Set<String> names, Registry<?> registry,
            Map<?, ?> tags, List<?> selectedTags, CallbackInfo ci,
            @Share("names") LocalRef<IdentityHashMap<ResourceLocation, String>> cache) {
        int patterns = 0;
        for (String rule : rules) {
            if (rule != null && !rule.startsWith("#") && rule.indexOf('*') >= 0 && ++patterns == 2) {
                cache.set(new IdentityHashMap<>());
                return;
            }
        }
    }

    @WrapOperation(method = "addWithWildcards", require = 0, allow = 2,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/resources/ResourceLocation;toString()Ljava/lang/String;"))
    private static String exile$reuseRegistryName(ResourceLocation id, Operation<String> original,
            @Share("names") LocalRef<IdentityHashMap<ResourceLocation, String>> cache) {
        var names = cache.get();
        if (names == null) return original.call(id);
        String name = names.get(id);
        if (name == null) {
            name = original.call(id);
            names.put(id, name);
        }
        return name;
    }
}
