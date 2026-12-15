package com.cybersicilian.exile_wilderness.world.wayworks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;

/** Substitution at the layout boundary. Null means the structure was not opted
 * in. A rejection by a selected plan is final, including during locate. */
public final class CustomLayouts {
    private CustomLayouts() {}
    private static final boolean TRACE=Boolean.getBoolean("exile.wayworks.audit");
    private static final java.util.Set<ResourceLocation> OBSERVED=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final boolean ENABLED=Boolean.getBoolean("exile.wayworks.customLayouts");
    private static final Map<ResourceLocation,Profile> PLANS=ENABLED ? load() : Map.of();

    record Profile(ResourceLocation id, JsonObject data, HeightProvider height) {
        int number(String key,int def) { return data.has(key) ? data.get(key).getAsInt() : def; }
        boolean flag(String key) { return data.has(key) && data.get(key).getAsBoolean(); }
        String string(String key,String def) { return data.has(key) ? data.get(key).getAsString() : def; }
        String route() { return string("layout",""); }
        String path() { return id.getPath(); }
    }

    private static Map<ResourceLocation,Profile> load() {
        var result=new HashMap<ResourceLocation,Profile>();
        try (var in=new InputStreamReader(Objects.requireNonNull(CustomLayouts.class
                .getResourceAsStream("/wayworks/custom_layouts.json")),StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
                var id=ResourceLocation.parse(entry.getKey());
                var data=entry.getValue().getAsJsonObject();
                var raw=data.getAsJsonObject("start_height");
                if (raw!=null && raw.has("type") && raw.get("type").getAsString().equals("minecraft:constant"))
                    raw=raw.getAsJsonObject("value");
                var height=raw==null ? null : HeightProvider.CODEC.parse(JsonOps.INSTANCE,raw).getOrThrow();
                result.put(id,new Profile(id,data,height));
            }
        } catch (IOException problem) {
            throw new IllegalStateException("Wayworks layout manifest",problem);
        }
        return Map.copyOf(result);
    }

    private static Profile profile(RegistryAccess access, Structure structure) {
        if (!ENABLED) return null;
        var id=access.registryOrThrow(Registries.STRUCTURE).getKey(structure);
        var profile=id==null ? null : PLANS.get(id);
        if (profile==null) return null;
        var type=BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
        return type!=null && type.toString().equals(profile.string("type","")) ? profile : null;
    }

    static String layout(RegistryAccess access,Structure structure) {
        var p=profile(access,structure);
        return p==null ? null : "custom/"+p.route();
    }

    public static Optional<GenerationStub> plan(Structure structure,GenerationContext ctx) {
        if (!ENABLED || !StructureStarts.enabled(ctx.chunkGenerator(),ctx.structureTemplateManager())) return null;
        var p=profile(ctx.registryAccess(),structure);
        if (p==null) return null;
        if (TRACE && OBSERVED.add(p.id()))
            com.cybersicilian.exile_wilderness.ExileWilderness.LOGGER.info(
                    "Wayworks layout attempted {} via {} at {}",p.id(),p.route(),ctx.chunkPos());
        return switch (p.route()) {
            case "pool","wing" -> CustomPools.layout(p,ctx,structure);
            case "terrain" -> TerrainPieces.layout(p,ctx,structure);
            case "forest" -> ForestPieces.layout(p,ctx,structure);
            case "site" -> SitePieces.layout(p,ctx);
            default -> throw new IllegalStateException("No Wayworks layout for "+p.id());
        };
    }
}
