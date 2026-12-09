package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

/**
 * The Foundry's rosters, by level, from {@code data/<namespace>/exile/foundry_spawns/<level>.json}: {@code guardians},
 * the weighted hostiles that keep its halls dangerous, and {@code dwellers}, the small life that lives in them (bats,
 * roaches, salamanders); either list may be left out. Files for the same level from several packs add up. The levels
 * the Foundry asks for are {@link #UPPER} (the Archive down to the Keeper) and {@link #DEEP} (the Keeper's level and
 * the labyrinth under it).
 */
public final class FoundrySpawnTable extends SimpleJsonResourceReloadListener {
    public static final String UPPER = "upper";
    public static final String DEEP = "deep";

    record Entry(ResourceLocation entity, int weight) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("entity").forGetter(Entry::entity),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Entry::weight)
        ).apply(i, Entry::new));
    }

    /** One file: its guardians and its dwellers. */
    record Roster(List<Entry> guardians, List<Entry> dwellers) {
        static final Codec<Roster> CODEC = RecordCodecBuilder.create(i -> i.group(
                Entry.CODEC.listOf().optionalFieldOf("guardians", List.of()).forGetter(Roster::guardians),
                Entry.CODEC.listOf().optionalFieldOf("dwellers", List.of()).forGetter(Roster::dwellers)
        ).apply(i, Roster::new));
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static volatile Map<String, List<Entry>> levels = Map.of();
    private static volatile Map<String, List<Entry>> dwellers = Map.of();

    public FoundrySpawnTable() {
        super(GSON, "exile/foundry_spawns");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, List<Entry>> loaded = new HashMap<>();
        Map<String, List<Entry>> life = new HashMap<>();
        files.forEach((id, json) -> Roster.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> ExileFrontier.LOG.error("Foundry spawns {} are invalid: {}", id, error))
                .ifPresent(roster -> {
                    add(id, roster.guardians(), loaded);
                    add(id, roster.dwellers(), life);
                }));
        loaded.replaceAll((k, v) -> List.copyOf(v));
        life.replaceAll((k, v) -> List.copyOf(v));
        levels = Map.copyOf(loaded);
        dwellers = Map.copyOf(life);
        ExileFrontier.LOG.info("Loaded the Foundry's guardians for {} levels, dwellers for {}", loaded.size(), life.size());
    }

    private static void add(ResourceLocation id, List<Entry> entries, Map<String, List<Entry>> into) {
        for (Entry e : entries) {
            if (BuiltInRegistries.ENTITY_TYPE.containsKey(e.entity())) {
                into.computeIfAbsent(id.getPath(), k -> new ArrayList<>()).add(e);
            } else {
                ExileFrontier.LOG.warn("Foundry spawns {} name an unknown entity {}", id, e.entity());
            }
        }
    }

    /** A weighted pick from a level's guardians, or null if the level has none. */
    @Nullable
    static EntityType<?> pick(String level, RandomSource random) {
        return weighted(levels.getOrDefault(level, List.of()), random);
    }

    /** A weighted pick from a level's dwellers, or null if the level has none. */
    @Nullable
    static EntityType<?> dweller(String level, RandomSource random) {
        return weighted(dwellers.getOrDefault(level, List.of()), random);
    }

    @Nullable
    private static EntityType<?> weighted(List<Entry> roster, RandomSource random) {
        int total = 0;
        for (Entry e : roster) {
            total += e.weight();
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (Entry e : roster) {
            roll -= e.weight();
            if (roll < 0) {
                return BuiltInRegistries.ENTITY_TYPE.get(e.entity());
            }
        }
        return null;
    }
}
