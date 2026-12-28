package com.cybersicilian.exile_core.mixin.compat.sereneseasons;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Cache only one immutable dimension name. The live list is still consulted on every query. */
@Mixin(targets = "sereneseasons.config.SeasonsConfig", remap = false)
abstract class DimensionNameMixin {
    @Unique private volatile Map.Entry<ResourceLocation, String> exile$lastDimension;

    @Redirect(method = "isDimensionWhitelisted", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/resources/ResourceLocation;toString()Ljava/lang/String;"))
    private String exile$dimensionName(ResourceLocation id) {
        var entry = exile$lastDimension;
        if (entry != null && entry.getKey() == id) return entry.getValue();
        String name = id.toString();
        exile$lastDimension = Map.entry(id, name);
        return name;
    }
}
