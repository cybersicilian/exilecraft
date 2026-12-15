package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * Who spawns together, and who spawns seldom (docs/plans/mob-rosters.md § "How mobs scale", layers 4 and 6; #3521).
 * Each file under {@code data/<ns>/exile/spawn_packs/} may hold two lists.
 *
 * <p>{@code "packs"}: {@code {"leader", "chance"?, "with": [{"entity", "min"?, "max"?, "chance"?}]}}. When the leader
 * spawns naturally or is placed by a structure's roster, the pack rolls its {@code chance} (default 1) and each
 * follower rolls its own; those that come spawn beside the leader as reinforcements, so they are scaled for a party
 * ({@code PartyMobs}) and call in no pack of their own. This is how a fight grows by composition: a caller with two
 * commons and a flyer, a caster with its swarm.
 *
 * <p>{@code "rare"}: {@code {"entity", "chance"?, "alone"?}}. A rare mob's natural spawn goes ahead only on its
 * {@code chance} (default {@link #RARE_CHANCE}), and never while another of its kind is within {@code alone} blocks
 * (default {@link #RARE_ALONE}). Its file is generated from the bestiary pages that carry {@code "rare": true}
 * ({@code tools/progression/spawn_packs.py}), so the page stays the one place a mob is called rare.
 *
 * <p>Entities whose mod is not loaded are skipped. Spawn eggs, spawners and commands are never touched.
 */
public final class SpawnPacks extends SimpleJsonResourceReloadListener {
    public static final SpawnPacks INSTANCE = new SpawnPacks();
    public static final double RARE_CHANCE = 0.25;
    public static final int RARE_ALONE = 128;

    /** One follower of a pack. */
    public record Follower(EntityType<?> type, int min, int max, double chance) {}

    /** One pack a leader may bring. */
    public record Pack(double chance, List<Follower> with) {}

    /** How seldom a rare mob comes. */
    public record Rare(double chance, int alone) {}

    private volatile Map<EntityType<?>, List<Pack>> packs = Map.of();
    private volatile Map<EntityType<?>, Rare> rare = Map.of();

    private SpawnPacks() {
        super(new Gson(), "exile/spawn_packs");
    }

    /** Called once from {@link FiniteWorld#init}. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(SpawnPacks::onPosition);
        NeoForge.EVENT_BUS.addListener(SpawnPacks::onSpawn);
    }

    /** The packs {@code type} may lead (empty for most). */
    public static List<Pack> packsOf(EntityType<?> type) {
        return INSTANCE.packs.getOrDefault(type, List.of());
    }

    /** Whether {@code type} is a rare spawn. */
    public static boolean isRare(EntityType<?> type) {
        return INSTANCE.rare.containsKey(type);
    }

    /** The followers a leader of {@code type} brings this time, as (type, count) rolled on {@code random}. */
    public static Map<EntityType<?>, Integer> roll(EntityType<?> type, RandomSource random) {
        Map<EntityType<?>, Integer> come = new HashMap<>();
        for (Pack pack : packsOf(type)) {
            if (random.nextDouble() >= pack.chance()) continue;
            for (Follower f : pack.with()) {
                if (random.nextDouble() >= f.chance()) continue;
                int n = f.min() + (f.max() > f.min() ? random.nextInt(f.max() - f.min() + 1) : 0);
                if (n > 0) come.merge(f.type(), n, Integer::sum);
            }
            break; // one pack a leader
        }
        return come;
    }

    private static void onPosition(MobSpawnEvent.PositionCheck e) {
        if (e.getSpawnType() != MobSpawnType.NATURAL) return;
        Mob mob = e.getEntity();
        Rare r = INSTANCE.rare.get(mob.getType());
        if (r == null) return;
        ServerLevel level = e.getLevel().getLevel();
        boolean crowded = !level.getEntities(mob.getType(), new AABB(e.getX(), e.getY(), e.getZ(), e.getX(), e.getY(), e.getZ())
                .inflate(r.alone()), other -> other.isAlive()).isEmpty();
        if (crowded || level.random.nextDouble() >= r.chance()) e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    private static void onSpawn(FinalizeSpawnEvent e) {
        MobSpawnType why = e.getSpawnType();
        if (why != MobSpawnType.NATURAL && why != MobSpawnType.STRUCTURE) return;
        Mob leader = e.getEntity();
        if (packsOf(leader.getType()).isEmpty()) return;
        ServerLevel level = e.getLevel().getLevel();
        Map<EntityType<?>, Integer> come = roll(leader.getType(), leader.getRandom());
        if (come.isEmpty()) return;
        BlockPos at = leader.blockPosition();
        level.getServer().execute(() -> come.forEach((type, n) -> join(level, type, at, n))); // after this spawn settles
    }

    /** Spawns {@code count} of {@code type} beside {@code at}, as reinforcements. */
    private static void join(ServerLevel level, EntityType<?> type, BlockPos at, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos near = at.offset(level.random.nextInt(7) - 3, 0, level.random.nextInt(7) - 3);
            if (!level.getBlockState(near).getCollisionShape(level, near).isEmpty()
                    || !level.getBlockState(near.above()).getCollisionShape(level, near.above()).isEmpty()) {
                near = at;
            }
            type.spawn(level, near, MobSpawnType.REINFORCEMENT);
        }
    }

    private static Optional<EntityType<?>> type(JsonObject o, String key) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(GsonHelper.getAsString(o, key)));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<EntityType<?>, List<Pack>> readPacks = new HashMap<>();
        Map<EntityType<?>, Rare> readRare = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                for (JsonElement el : GsonHelper.getAsJsonArray(root, "packs", new JsonArray())) {
                    JsonObject o = el.getAsJsonObject();
                    Optional<EntityType<?>> leader = type(o, "leader");
                    if (leader.isEmpty()) continue; // its mod is not loaded
                    List<Follower> with = new ArrayList<>();
                    for (JsonElement w : GsonHelper.getAsJsonArray(o, "with")) {
                        JsonObject f = w.getAsJsonObject();
                        int min = GsonHelper.getAsInt(f, "min", 1);
                        type(f, "entity").ifPresent(t -> with.add(new Follower(t, min,
                                Math.max(min, GsonHelper.getAsInt(f, "max", min)), GsonHelper.getAsDouble(f, "chance", 1.0))));
                    }
                    if (!with.isEmpty()) {
                        readPacks.computeIfAbsent(leader.get(), t -> new ArrayList<>())
                                .add(new Pack(GsonHelper.getAsDouble(o, "chance", 1.0), List.copyOf(with)));
                    }
                }
                for (JsonElement el : GsonHelper.getAsJsonArray(root, "rare", new JsonArray())) {
                    JsonObject o = el.getAsJsonObject();
                    type(o, "entity").ifPresent(t -> readRare.put(t, new Rare(GsonHelper.getAsDouble(o, "chance", RARE_CHANCE),
                            GsonHelper.getAsInt(o, "alone", RARE_ALONE))));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad spawn packs file {}: {}", file, ex.getMessage());
            }
        });
        readPacks.replaceAll((t, l) -> List.copyOf(l));
        packs = Map.copyOf(readPacks);
        rare = Map.copyOf(readRare);
    }
}
