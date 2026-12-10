package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Structures held to one ring (#618, the bosses family's hook 2). Oceans and caves pass the ring filter, so a structure
 * that lives in them would start in every ring, by spawn too. One listed in data/exile_wilderness/rings/structures.json
 * (structure id to its minimum ring's name) may start only in a chunk whose cell lies in that ring or farther out.
 * Unlisted structures are untouched. The rule is registered with Exile Core's
 * StructureVetoes, so generation, /locate, explorer maps and the world map all skip a refused spot (#763, #1683).
 */
public final class RingStructures {
    static final ResourceLocation CONFIG = ExileWilderness.id("rings/structures.json");
    private static volatile Map<ResourceLocation, String> rings = Map.of();

    private RingStructures() {
    }

    /** Reads the list (RingInstaller, as the overworld loads); a missing or broken file means none are held. */
    static void load(ResourceManager resources) {
        Map<ResourceLocation, String> out = new HashMap<>();
        resources.getResource(CONFIG).ifPresent(res -> {
            try (Reader reader = res.openAsReader()) {
                for (Map.Entry<String, JsonElement> e : JsonParser.parseReader(reader).getAsJsonObject()
                        .getAsJsonObject("structures").entrySet()) {
                    out.put(ResourceLocation.parse(e.getKey()), e.getValue().getAsString());
                }
            } catch (Exception ex) {
                ExileWilderness.LOGGER.error("Can't read {}: no structure is held to a ring.", CONFIG, ex);
            }
        });
        rings = Map.copyOf(out);
    }

    /** True when the structure has a minimum ring and this chunk's cell lies inside it. */
    public static boolean refuses(ChunkGenerator generator, Holder<Structure> structure, ChunkPos chunk) {
        if (rings.isEmpty() || !(generator.getBiomeSource() instanceof RingBiomeSource source) || source.layout() == null) {
            return false;
        }
        String wanted = structure.unwrapKey().map(k -> rings.get(k.location())).orElse(null);
        if (wanted == null) {
            return false;
        }
        return !source.layout().atOrBeyond(wanted, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
    }
}
