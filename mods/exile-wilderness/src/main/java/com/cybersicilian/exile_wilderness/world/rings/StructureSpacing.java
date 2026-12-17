package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_core.world.structure.StructureVetoes;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Keeps the overworld's structures off each other across their sets (#3561). Vanilla lets a set name one other to stay
 * clear of; data/exile_wilderness/structures/spacing.json ranks them all, most important first, each with how many
 * chunks it reaches from its start. A start is refused where a set ranked above it starts within both reaches: by that
 * set's own placement, in a biome it takes, and not itself refused. Nothing generated is read, so the answer is the same
 * whichever chunk comes first. Registered with Exile Core's StructureVetoes, like {@link RingStructures}.
 */
public final class StructureSpacing {
    static final ResourceLocation CONFIG = ExileWilderness.id("structures/spacing.json");
    /** A height on the surface in most land: the altitude bands above it are no concern of a site's. */
    private static final int SURFACE = QuartPos.fromBlock(80);

    private record Ranked(int rank, StructureSet set, int reach) {
    }

    /** The overworld's rule, the sets in order. A structure in several sets goes by the first. */
    private record Plan(ServerLevel level, ChunkGenerator generator, List<Ranked> sets,
                        Map<ResourceKey<Structure>, Ranked> byStructure) {
        boolean refuses(Ranked own, ChunkPos chunk) {
            ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
            for (Ranked above : sets.subList(0, own.rank)) {
                int reach = above.reach + own.reach;
                for (int x = chunk.x - reach; x <= chunk.x + reach; x++) {
                    for (int z = chunk.z - reach; z <= chunk.z + reach; z++) {
                        if (above.set.placement().isStructureChunk(state, x, z) && starts(above.set, new ChunkPos(x, z))) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        /** Whether any of the set's structures takes the biome here and no rule refuses it (only ranks above ask on). */
        private boolean starts(StructureSet set, ChunkPos chunk) {
            Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(chunk.getMiddleBlockX()), SURFACE,
                    QuartPos.fromBlock(chunk.getMiddleBlockZ()), level.getChunkSource().randomState().sampler());
            for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                if (entry.structure().value().biomes().contains(biome)
                        && !StructureVetoes.refuses(generator, entry.structure(), chunk)) {
                    return true;
                }
            }
            return false;
        }
    }

    @Nullable
    private static volatile Plan plan;

    private StructureSpacing() {
    }

    /** Reads the ranks (RingInstaller, as the overworld loads); a missing or broken file means no rule. */
    static void load(ServerLevel level) {
        plan = null;
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        level.getServer().getResourceManager().getResource(CONFIG).ifPresent(res -> {
            List<Ranked> sets = new ArrayList<>();
            Map<ResourceKey<Structure>, Ranked> byStructure = new HashMap<>();
            try (Reader reader = res.openAsReader()) {
                for (JsonElement e : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("sets")) {
                    JsonObject o = e.getAsJsonObject();
                    StructureSet set = registry.get(ResourceLocation.parse(o.get("set").getAsString()));
                    if (set == null) {
                        continue;
                    }
                    Ranked ranked = new Ranked(sets.size(), set, o.get("reach").getAsInt());
                    sets.add(ranked);
                    set.structures().forEach(s -> s.structure().unwrapKey().ifPresent(k -> byStructure.putIfAbsent(k, ranked)));
                }
                plan = new Plan(level, level.getChunkSource().getGenerator(), List.copyOf(sets), Map.copyOf(byStructure));
            } catch (Exception ex) {
                ExileWilderness.LOGGER.error("Can't read {}: structures of different sets may overlap.", CONFIG, ex);
            }
        });
    }

    public static void onServerStopped() {
        plan = null;
    }

    /** True where a more important structure stands too near. */
    public static boolean refuses(ChunkGenerator generator, Holder<Structure> structure, ChunkPos chunk) {
        Plan p = plan;
        if (p == null || p.generator != generator) {
            return false;
        }
        Ranked own = structure.unwrapKey().map(p.byStructure::get).orElse(null);
        return own != null && p.refuses(own, chunk);
    }
}
