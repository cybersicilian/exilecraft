package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A creature's growth stage from its Exile level (#2497, mobs-for-scaling P3): the same model young in the act it appears
 * and grown acts later, from {@code data/<ns>/exile/mob_stages/*.json}:
 * <pre>{ "stages": [ { "entity": "iceandfire:fire_dragon", "key": "AgeTicks", "scale": 24000,
 *   "skip_if_true": ["TamedDragon"],
 *   "by_level": [ { "to": 450, "value": 30 }, { "to": 650, "value": 60 }, { "to": 1000, "value": 100 } ] } ] }</pre>
 * The first time a listed creature ticks on the server it gets its level ({@link MobLevels#levelOf}: its band, where it
 * spawned) and its int NBT field {@code key} is set to the value of the first step whose {@code to} reaches that level,
 * times {@code scale}. The field goes in through the entity's own save and load, as {@code /data merge} does, so the mod
 * that owns the creature reads it as a saved one. It happens once ({@link #DONE} in the persistent data), only on the
 * server thread (so spawns from world generation, which run off it, are staged on their first tick), and never to a
 * creature with a {@code skip_if_true} field set (a hatchling's owner, a tamed pet: raised creatures keep the age they
 * have). A creature no band names is left as it is. Nothing here names a mod: the game reads the table.
 */
public final class MobStages extends SimpleJsonResourceReloadListener {
    public static final MobStages INSTANCE = new MobStages();
    /** Persistent-data flag: this creature has been staged. */
    public static final String DONE = "exile_core:staged";

    /** One step: levels up to {@code to} get {@code value} (before the scale). */
    public record Step(int to, int value) {}

    /** One creature type's rule. */
    public record Rule(String key, int scale, List<String> skipIfTrue, List<Step> steps) {
        /** The value for a level: the first step reaching it, else the last, times the scale. */
        public int valueFor(int level) {
            for (Step s : steps) if (level <= s.to()) return s.value() * scale;
            return steps.get(steps.size() - 1).value() * scale;
        }
    }

    private volatile Map<EntityType<?>, Rule> rules = Map.of();

    private MobStages() { super(new Gson(), "exile/mob_stages"); }

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        game.addListener(INSTANCE::onTick);
    }

    private void onTick(EntityTickEvent.Pre event) {
        Entity mob = event.getEntity();
        if (!(mob.level() instanceof ServerLevel) || rules.isEmpty()) return;
        Rule rule = rules.get(mob.getType());
        if (rule == null || mob.getPersistentData().getBoolean(DONE)) return;
        mob.getPersistentData().putBoolean(DONE, true);
        CompoundTag tag = mob.saveWithoutId(new CompoundTag());
        for (String skip : rule.skipIfTrue()) if (tag.getBoolean(skip)) return;
        MobLevels.levelOf(mob).ifPresent(level -> {
            tag.putInt(rule.key(), rule.valueFor(level));
            mob.load(tag);
        });
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<EntityType<?>, Rule> loaded = new HashMap<>();
        files.forEach((file, json) -> {
            for (JsonElement e : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "stages", new JsonArray())) {
                try {
                    JsonObject o = e.getAsJsonObject();
                    EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(
                            ResourceLocation.parse(GsonHelper.getAsString(o, "entity"))).orElse(null);
                    if (type == null) continue; // the creature's mod is absent
                    loaded.put(type, parse(o));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad mob stage in {}: {} ({})", file, e, ex.getMessage());
                }
            }
        });
        rules = Map.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} mob stage rules", rules.size());
    }

    static Rule parse(JsonObject o) {
        List<Step> steps = new ArrayList<>();
        for (JsonElement s : GsonHelper.getAsJsonArray(o, "by_level")) {
            JsonObject so = s.getAsJsonObject();
            steps.add(new Step(GsonHelper.getAsInt(so, "to"), GsonHelper.getAsInt(so, "value")));
        }
        if (steps.isEmpty()) throw new IllegalArgumentException("no by_level steps");
        steps.sort((a, b) -> Integer.compare(a.to(), b.to()));
        List<String> skip = new ArrayList<>();
        for (JsonElement s : GsonHelper.getAsJsonArray(o, "skip_if_true", new JsonArray())) skip.add(s.getAsString());
        return new Rule(GsonHelper.getAsString(o, "key"), GsonHelper.getAsInt(o, "scale", 1), List.copyOf(skip),
                List.copyOf(steps));
    }
}
