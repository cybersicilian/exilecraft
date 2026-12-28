package com.cybersicilian.exile_core.mixin.perf;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * AzureLib 3.2.10 scans the same model and animation paths as GeckoLib. Skip the redundant parse
 * only for an audited GeckoLib mod's own resources. Leave overrides from other packs in the map.
 */
@Pseudo
@Mixin(targets = "mod.azure.azurelib.common.cache.AzResourceCache", remap = false)
abstract class CompactGeometryMixin {
    @ModifyExpressionValue(method = "lambda$loadResources$1", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/ResourceManager;"
                    + "listResources(Ljava/lang/String;Ljava/util/function/Predicate;)Ljava/util/Map;"))
    private static Map<ResourceLocation, Resource> exile$singleGeometryCache(Map<ResourceLocation, Resource> all) {
        if (!Boolean.parseBoolean(System.getProperty("exilecraft.optimize.azure", "true"))
                || Boolean.getBoolean("exilecraft.keepAzureCopies")) return all;
        Map<ResourceLocation, Resource> kept = null;
        for (var item : all.entrySet()) {
            String namespace = item.getKey().getNamespace();
            switch (namespace) {
                // .7 client audit, including nested jars. Keep the actual AzureLib consumer
                // (Mobs of Mythology), unrelated formats and any unrecognized supplier.
                case "exile_frontier", "celestech", "superbwarfare", "irons_spellbooks", "neovitae", "oritech",
                     "exile_core", "aquamirae", "ars_additions", "ars_creo", "ars_nouveau", "celestisynth",
                     "cgs", "clay", "crittersandcompanions", "duckling", "dustydecorations", "endermanoverhaul",
                     "farmers_spell", "hexalia", "hybrid_birds", "irons_artifice", "irons_lib", "mowziesmobs",
                     "not_enough_glyphs", "ntgl", "pantographsandwires", "ribbits", "terramity", "the_sift" -> {
                    Resource resource = item.getValue();
                    if (resource.source() == null || !("mod/" + namespace).equals(resource.sourcePackId())) continue;
                    if (kept == null) kept = new LinkedHashMap<>(all);
                    kept.remove(item.getKey());
                }
            }
        }
        return kept == null ? all : kept;
    }
}
