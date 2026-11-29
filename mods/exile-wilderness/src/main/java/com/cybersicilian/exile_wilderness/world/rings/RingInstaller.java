package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Puts the ring layout on the overworld before its levels are made. The layout itself is data:
 * data/exile_wilderness/rings/overworld.json, so the act mapping can change without code.
 */
public final class RingInstaller {
    static final ResourceLocation CONFIG = ExileWilderness.id("rings/overworld.json");

    private RingInstaller() {
    }

    /**
     * Runs when the overworld level is made: after TerraBlender has put its regions (redwood grove, Verdigris Wilds)
     * into the climate map, which it only does for a plain multi-noise source, and before any chunk generates.
     */
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        MinecraftServer server = level.getServer();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        long seed = server.getWorldData().worldGenOptions().seed();
        RingBiomeSource rings;
        if (generator.getBiomeSource() instanceof RingBiomeSource existing) {
            rings = existing;
        } else {
            rings = new RingBiomeSource(generator.getBiomeSource(), seed);
            generator.biomeSource = rings;
        }
        Optional<Resource> res = server.getResourceManager().getResource(CONFIG);
        if (res.isEmpty()) {
            ExileWilderness.LOGGER.warn("No {}: the overworld has no rings.", CONFIG);
            return;
        }
        try (Reader reader = res.get().openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
            List<RingLayout.Ring> list = new ArrayList<>();
            for (JsonElement e : json.getAsJsonArray("rings")) {
                JsonObject r = e.getAsJsonObject();
                list.add(new RingLayout.Ring(r.get("name").getAsString(), r.get("outer").getAsInt(),
                        resolve(biomes, r.getAsJsonArray("land"), rings), resolve(biomes, r.getAsJsonArray("mountain"), rings)));
            }
            RingLayout layout = new RingLayout(rings.seed,
                    intOr(json, "cell_size", 320), intOr(json, "warp", 96), intOr(json, "unlisted_from", 2),
                    intOr(json, "anchors_per_biome", 2), list);
            rings.setLayout(layout);
            ExileWilderness.LOGGER.info("Overworld rings: {} rings to {} blocks, {} anchor cells, cell size {}.",
                    list.size(), list.isEmpty() ? 0 : list.get(list.size() - 1).outer(), layout.anchors.size(), layout.cellSize);
        } catch (Exception ex) {
            ExileWilderness.LOGGER.error("Can't read {}: the overworld has no rings.", CONFIG, ex);
        }
    }

    /** Ids and #tags; a biome the climate map can't produce (a mod not installed, say) is skipped with a warning. */
    private static List<Holder<Biome>> resolve(Registry<Biome> biomes, JsonArray ids, RingBiomeSource source) {
        List<Holder<Biome>> out = new ArrayList<>();
        if (ids == null) {
            return out;
        }
        var possible = source.delegate().possibleBiomes();
        for (JsonElement e : ids) {
            String s = e.getAsString();
            if (s.startsWith("#")) {
                biomes.getTag(TagKey.create(Registries.BIOME, ResourceLocation.parse(s.substring(1))))
                        .ifPresent(set -> set.forEach(h -> {
                            if (possible.contains(h) && !out.contains(h)) {
                                out.add(h);
                            }
                        }));
                continue;
            }
            Optional<Holder.Reference<Biome>> h = biomes.getHolder(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(s)));
            if (h.isPresent() && possible.contains(h.get())) {
                if (!out.contains(h.get())) {
                    out.add(h.get());
                }
            } else {
                ExileWilderness.LOGGER.warn("Overworld rings: {} isn't in the overworld's climate map; skipped.", s);
            }
        }
        return out;
    }

    private static int intOr(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }
}
