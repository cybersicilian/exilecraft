package com.cybersicilian.exile_core.mixin.compat.punchy;

import com.cybersicilian.exile_core.client.optional.PunchyGeometry;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import punchy.client.model.BedrockGeoModel;
import punchy.client.model.ResourcePackGeoRegistry;

/**
 * Punchy! 3.2c's resource reload read and parsed every {@code models/**}{@code .json} of every namespace
 * ({@code loadModelBones}) to keep the ones its {@code punchy/**rp_geo_map.json} mappings name, a 30-second frame on
 * the 9 Dec FrameWatch (151,436 such entries across the pack's jars; #3079). Its only reader of those bones,
 * {@code getBonesForTarget}, looks them up by the mapped model id, so this skips the scan and, once
 * {@code load} has read the mappings, parses just the mapped models: {@link ResourcePackGeoRegistry#getMappedModelIds()}
 * (plain and enchantment-conditional), each read from the pack that wins it, as {@code listResources} gave it.
 * Punchy's {@code parseModelAsBones} reads one JSON object and follows no {@code parent}, so nothing beyond the mapped
 * files was ever used. A model that fails to read or parse is skipped, as Punchy did.
 */
@Mixin(value = ResourcePackGeoRegistry.class, remap = false)
abstract class MappedModelBonesMixin {
    @Shadow @Final
    private static Map<ResourceLocation, BedrockGeoModel> MODEL_BONES;

    @Shadow
    private static BedrockGeoModel parseModelAsBones(JsonObject json) {
        throw new AssertionError();
    }

    @Shadow
    private static BedrockGeoModel parseGeo(JsonObject json) {
        throw new AssertionError();
    }

    @Unique private static volatile PunchyGeometry exile$unmapped;

    @Inject(method = "load", at = @At("HEAD"))
    private static void exile$forgetGeometry(ResourceManager manager, CallbackInfo ci) {
        exile$unmapped = null;
    }

    @ModifyExpressionValue(method = "loadGeoModels", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/ResourceManager;"
                    + "listResources(Ljava/lang/String;Ljava/util/function/Predicate;)Ljava/util/Map;"))
    private static Map<ResourceLocation, Resource> exile$deferUnmapped(Map<ResourceLocation, Resource> all,
            ResourceManager manager) {
        var mod = ModList.get().getModContainerById("punchy").orElse(null);
        if (mod == null || !"3.2c".equals(mod.getModInfo().getVersion().toString())) return all;
        var deferred = new PunchyGeometry();
        var eager = deferred.defer(all, manager, MappedModelBonesMixin::parseGeo);
        exile$unmapped = deferred;
        return eager;
    }

    @ModifyReturnValue(method = "getGeoModel", at = @At("RETURN"), require = 1)
    private static BedrockGeoModel exile$directLookup(BedrockGeoModel model, ResourceLocation id) {
        var cache = exile$unmapped;
        return model == null && id != null && cache != null ? cache.lookup(id) : model;
    }

    @Inject(method = "loadModelBones", at = @At("HEAD"), cancellable = true)
    private static void exile$skipScan(ResourceManager manager, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "load", at = @At("TAIL"))
    private static void exile$loadMapped(ResourceManager manager, CallbackInfo ci) {
        if (manager == null) return;
        Collection<ResourceLocation> mapped = new HashSet<>(ResourcePackGeoRegistry.getMappedModelIds());
        for (ResourceLocation id : mapped) {
            if (id == null || MODEL_BONES.containsKey(id)) continue;
            Optional<Resource> found = manager.getResource(id);
            if (found.isEmpty()) continue;
            try (Reader reader = new InputStreamReader(found.get().open(), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                BedrockGeoModel bones = parseModelAsBones(json);
                if (bones != null) MODEL_BONES.put(id, bones);
            } catch (Exception e) {
                // as Punchy's own scan: a model it cannot read is left out
            }
        }
    }
}
