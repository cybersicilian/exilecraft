package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.SpawnRange;
import com.cybersicilian.exile.rules.bestiary.SpawnRange.Places;
import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The running world's {@link SpawnRange}: read from each dimension's generators once the server has started, so it
 * holds every biome and structure the world can ever generate (with biome and structure modifiers applied), not the
 * terrain made so far. Read again when tags reload; reset to {@link SpawnRange#ANYWHERE} when the server stops.
 */
public final class WorldRange {
    private static volatile SpawnRange current = SpawnRange.ANYWHERE;
    private static volatile Map<String, int[]> groups = Map.of();

    private WorldRange() {}

    public static SpawnRange current() { return current; }

    /** The fewest and most of a creature that spawn together anywhere in this world, by entity id. */
    static Map<String, int[]> groups() { return groups; }

    static void onStarted(ServerStartedEvent e) { current = read(e.getServer()); }

    static void onStopped(ServerStoppedEvent e) {
        current = SpawnRange.ANYWHERE;
        groups = Map.of();
    }

    static void onTags(TagsUpdatedEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && server != null && server.isReady()) {
            current = read(server);
        }
    }

    static SpawnRange read(MinecraftServer server) {
        Registry<Biome> biomeReg = server.registryAccess().registryOrThrow(Registries.BIOME);
        Registry<Structure> structureReg = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Set<String> dims = new HashSet<>(), biomes = new HashSet<>(), biomeTags = new HashSet<>();
        Set<String> structures = new HashSet<>(), structureTags = new HashSet<>();
        Map<String, int[]> natural = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            dims.add(level.dimension().location().toString());
            Set<Holder<Biome>> possible = level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
            for (Holder<Biome> biome : possible) {
                biome.unwrapKey().ifPresent(k -> biomes.add(k.location().toString()));
                biome.tags().forEach(t -> biomeTags.add(t.location().toString()));
                for (MobCategory category : MobCategory.values()) addTypes(biome.value().getMobSettings().getMobs(category), natural);
            }
            for (Holder<StructureSet> set : level.getChunkSource().getGeneratorState().possibleStructureSets()) {
                for (StructureSet.StructureSelectionEntry entry : set.value().structures()) {
                    Holder<Structure> structure = entry.structure();
                    // A set is possible when any of its structures is; each structure needs a biome of its own.
                    if (structure.value().biomes().stream().noneMatch(possible::contains)) continue;
                    structure.unwrapKey().ifPresent(k -> structures.add(k.location().toString()));
                    structure.tags().forEach(t -> structureTags.add(t.location().toString()));
                    for (StructureSpawnOverride o : structure.value().spawnOverrides().values()) addTypes(o.spawns(), natural);
                }
            }
        }
        SpawnRange range = new SpawnRange(new Places(dims, dims),
                new Places(ids(biomeReg.registryKeySet()), biomes), new Places(tags(biomeReg.getTagNames()), biomeTags),
                new Places(ids(structureReg.registryKeySet()), structures), new Places(tags(structureReg.getTagNames()), structureTags),
                Set.copyOf(natural.keySet()));
        groups = natural;
        ExileCore.LOGGER.info("Bestiary: this world can hold {} of {} biomes and {} of {} structures; {} creatures spawn naturally",
                biomes.size(), biomeReg.size(), structures.size(), structureReg.size(), natural.size());
        return range;
    }

    private static void addTypes(WeightedRandomList<SpawnerData> spawns, Map<String, int[]> into) {
        for (SpawnerData d : spawns.unwrap()) {
            into.merge(BuiltInRegistries.ENTITY_TYPE.getKey(d.type).toString(), new int[] {d.minCount, d.maxCount},
                    (a, b) -> new int[] {Math.min(a[0], b[0]), Math.max(a[1], b[1])});
        }
    }

    private static <T> Set<String> ids(Set<ResourceKey<T>> keys) {
        return keys.stream().map(k -> k.location().toString()).collect(Collectors.toSet());
    }

    private static <T> Set<String> tags(Stream<TagKey<T>> keys) {
        return keys.map(k -> k.location().toString()).collect(Collectors.toSet());
    }
}
