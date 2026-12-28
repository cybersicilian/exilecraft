package com.cybersicilian.exile_core.client.optional;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import punchy.client.model.BedrockGeoModel;

/** Punchy 3.2c imports every .geo.json even without any geometry mappings. */
public final class PunchyGeometry {
    private final Map<ResourceLocation, Supplier<BedrockGeoModel>> pending = new HashMap<>();

    public Map<ResourceLocation, Resource> defer(Map<ResourceLocation, Resource> all, ResourceManager manager,
            Function<JsonObject, BedrockGeoModel> parser) {
        if (Boolean.getBoolean("exilecraft.eagerPunchyGeometry")
                || !Boolean.parseBoolean(System.getProperty("exilecraft.optimize.punchyGeometry", "true"))) return all;
        if (!manager.listResources("punchy", id ->
                id.getPath().startsWith("punchy/") && id.getPath().endsWith("rp_geo_map.json")).isEmpty()) return all;
        var eager = new LinkedHashMap<ResourceLocation, Resource>();
        all.forEach((id, resource) -> {
            if (resource.source() == null || !("mod/" + id.getNamespace()).equals(resource.sourcePackId())) {
                eager.put(id, resource);
            } else {
                // Keep only this load's winning resource. Cache misses as well as successful
                // parses, and release the resource after first lookup.
                pending.put(id, Suppliers.memoize(() -> read(resource, parser)));
            }
        });
        return eager;
    }

    public BedrockGeoModel lookup(ResourceLocation id) {
        var entry = pending.get(id);
        return entry == null ? null : entry.get();
    }

    private static BedrockGeoModel read(Resource resource, Function<JsonObject, BedrockGeoModel> parser) {
        try (var reader = new InputStreamReader(resource.open())) {
            return parser.apply(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception ignored) {
            // Same charset, parser and invalid-file behavior as loadGeoModels.
            return null;
        }
    }
}
