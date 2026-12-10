package com.cybersicilian.exile_core.recipes.found;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Where ore lies, read from the biomes' own placed features: which heights, and which biomes. */
final class Ores {
    /** The overworld's floor and roof, which heights may be written against. */
    private static final int FLOOR = -64, ROOF = 320;

    private Ores() {}

    static void read(MinecraftServer server, BiConsumer<ResourceLocation, Found.Place> to) {
        Map<Holder<PlacedFeature>, List<ResourceLocation>> biomes = new LinkedHashMap<>();
        server.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            for (HolderSet<PlacedFeature> step : b.value().getGenerationSettings().features()) {
                for (Holder<PlacedFeature> f : step) biomes.computeIfAbsent(f, k -> new java.util.ArrayList<>()).add(b.key().location());
            }
        });
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        biomes.forEach((feature, in) -> {
            if (!(feature.value().feature().value().config() instanceof OreConfiguration ore)) return;
            int[] y = heights(PlacedFeature.DIRECT_CODEC.encodeStart(ops, feature.value()).result().orElse(null));
            ResourceLocation id = feature.unwrapKey().map(k -> k.location()).orElse(BuiltInRegistries.BLOCK.getKey(ore.targetStates.get(0).state.getBlock()));
            ore.targetStates.stream().map(t -> BuiltInRegistries.ITEM.getKey(t.state.getBlock().asItem())).distinct()
                    .forEach(item -> to.accept(item, new Found.Place(Found.Kind.ORE, id, y[0], y[1], 1, in.stream().distinct().sorted().collect(Collectors.toList()))));
        });
    }

    private static int[] heights(JsonElement placed) {
        int[] y = {FLOOR, ROOF};
        if (!(placed instanceof JsonObject o) || !(o.get("placement") instanceof JsonArray steps)) return y;
        for (JsonElement e : steps) {
            if (!(e instanceof JsonObject step) || !step.get("type").getAsString().endsWith(":height_range") || !(step.get("height") instanceof JsonObject h)) continue;
            if (h.has("min_inclusive")) y[0] = Math.max(FLOOR, anchor(h.get("min_inclusive"), FLOOR));
            if (h.has("max_inclusive")) y[1] = Math.min(ROOF, anchor(h.get("max_inclusive"), ROOF));
            if (h.has("absolute") || h.has("above_bottom") || h.has("below_top")) y[0] = y[1] = anchor(h, FLOOR);
        }
        return y;
    }

    private static int anchor(JsonElement e, int or) {
        if (!(e instanceof JsonObject a)) return or;
        if (a.has("absolute")) return a.get("absolute").getAsInt();
        if (a.has("above_bottom")) return FLOOR + a.get("above_bottom").getAsInt();
        return a.has("below_top") ? ROOF - 1 - a.get("below_top").getAsInt() : or;
    }
}
