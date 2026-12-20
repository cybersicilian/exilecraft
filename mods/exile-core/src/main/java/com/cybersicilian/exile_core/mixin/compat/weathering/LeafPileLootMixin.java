package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.ordana.immersive_weathering.dynamicpack.ServerDynamicResourcesHandler;
import net.mehvahdjukaar.moonlight.api.resources.StaticResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leave the progression pack's layer drops in place for leaves that have no item (#3638). */
@Mixin(value = ServerDynamicResourcesHandler.class, remap = false)
abstract class LeafPileLootMixin {
    @Inject(method = "addLeafPileJson", at = @At("HEAD"), cancellable = true)
    private void exile$layerDrops(StaticResource template, String pile, String leaf, CallbackInfo ci) {
        if (template.location.getPath().startsWith("loot_table/") &&
                ("burnt_dt:dynamic_burnt_soul_leaves".equals(leaf)
                        || "burnt_dt:dynamic_smoldering_soul_leaves".equals(leaf))) ci.cancel();
    }
}
