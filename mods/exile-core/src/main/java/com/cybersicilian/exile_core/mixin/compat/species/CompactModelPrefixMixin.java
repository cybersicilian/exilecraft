package com.cybersicilian.exile_core.mixin.compat.species;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Avoid formatting a complete model key for every emissive prefix outside its namespace. */
@Pseudo
@Mixin(targets = "com.ninni.species.client.events.ClientEvents", remap = false)
abstract class CompactModelPrefixMixin {
    @WrapMethod(method = "lambda$modifyBakedModels$5", require = 0, allow = 1)
    private static boolean exile$matchesModel(ModelResourceLocation model, String prefix, Operation<Boolean> check) {
        var id = model == null ? null : model.id();
        if (id != null && id.getClass() == ResourceLocation.class && prefix != null) {
            var namespace = id.getNamespace();
            int length = Math.min(prefix.length(), namespace.length());
            if (!prefix.regionMatches(0, namespace, 0, length)
                    || prefix.length() > length && prefix.charAt(length) != ':') return false;
        }
        return check.call(model, prefix);
    }
}
