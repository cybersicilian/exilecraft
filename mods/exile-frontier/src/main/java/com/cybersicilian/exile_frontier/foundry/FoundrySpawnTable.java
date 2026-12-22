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
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The Foundry's rosters, by level, from {@code data/<namespace>/exile/foundry_spawns/<level>.json}: {@code guardians},
 * the weighted hostiles that keep its halls dangerous, and {@code dwellers}, the small life that lives in them (bats,
 * roaches, salamanders); either list may be left out. Files for the same level from several packs add up. The levels
 * the Foundry asks for are {@link #UPPER} (the Archive down to the Keeper) and {@link #DEEP} (the Keeper's level and
 * the labyrinth under it). An entry may name a {@code hand} item the mob carries and always drops.
 */
public final class FoundrySpawnTable extends SimpleJsonResourceReloadListener {
    public static final String UPPER = "upper";
    public static final String DEEP = "deep";
    /** Post-Second Starfall (Act 8+) Foundry rosters: Terraria's post-Plantera dungeon upgrade (#1198). */
    public static final String UPPER_STARFALL = "upper_starfall";
    public static final String DEEP_STARFALL = "deep_starfall";
    /** Room-kind rosters picked when a spawn lands in a recognizable chamber (#1198). */
    public static final String OSSUARY = "ossuary";
    public static final String CELLS = "cells";
    public static final String FORGE = "forge";

    /**
     * One roster line. {@code hand} is an item the mob carries in its main hand, in plain sight, and always drops: the
     * Foundry's key carriers hold a Cast Key (#56).
     */
    record Entry(ResourceLocation entity, int weight, Optional<ResourceLocation> hand, int group) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("entity").forGetter(Entry::entity),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Entry::weight),
                ResourceLocation.CODEC.optionalFieldOf("hand").forGetter(Entry::hand),
                ExtraCodecs.intRange(1, 5).optionalFieldOf("group", 1).forGetter(Entry::group)
        ).apply(i, Entry::new));

        EntityType<?> type() {
            return BuiltInRegistries.ENTITY_TYPE.get(entity);
        }

        /** Puts the entry's hand item in a freshly spawned mob's main hand, sure to drop. */
        void arm(Entity spawned) {
            if (hand.isEmpty() || !(spawned instanceof Mob mob) || !BuiltInRegistries.ITEM.containsKey(hand.get())) {
                return;
            }
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.get(hand.get())));
            mob.setDropChance(EquipmentSlot.MAINHAND, 2.0F);   // above 1: always drops, undamaged
        }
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
    static Entry pick(String level, RandomSource random) {
        return weighted(levels.getOrDefault(level, List.of()), random);
    }

    /** A weighted pick from a level's dwellers, or null if the level has none. */
    @Nullable
    static Entry dweller(String level, RandomSource random) {
        return weighted(dwellers.getOrDefault(level, List.of()), random);
    }

    @Nullable
    private static Entry weighted(List<Entry> roster, RandomSource random) {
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
                return e;
            }
        }
        return null;
    }
}
