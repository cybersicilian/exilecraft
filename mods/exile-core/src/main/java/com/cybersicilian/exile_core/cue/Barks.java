package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * What a speaking foe says at the moments of a fight (docs/dialogue/README.md § Barks): {@code
 * data/<ns>/exile/barks/<id>.json}, one file per entity type. Every line is a tell or a pointer, never colour: what it is
 * about to do, what just changed, where its fall leads. A bark is said aloud ({@link Words#say}), so a speaker of a
 * tongue (docs/languages.md) is understood only as far as the listener knows that tongue: a fluent ear hears an
 * evoker's warning, a stranger hears noise.
 * <pre>{
 *   "entity": "minecraft:evoker",
 *   "on": {
 *     "sighted": ["exile_core.bark.evoker.sighted.1"],   // it takes a player for its target (once a fight)
 *     "below_50": ["exile_core.bark.evoker.half.1"],     // its health first falls under 50% (any whole percent)
 *     "slew": ["..."],                                    // it kills a player
 *     "death": ["..."]                                    // it dies
 *   }
 * }</pre>
 */
public final class Barks extends SimpleJsonResourceReloadListener {
    public static final Barks INSTANCE = new Barks();
    /** Where a speaker keeps what it has said this fight (its persistent data); the GameTest reads it. */
    static final String SAID = "exile_barks_said";
    /** A sighting is said again only after the speaker has been this long without saying one (a new fight). */
    static final long SIGHTED_AGAIN = 2400;

    private volatile Map<String, Map<String, List<String>>> byEntity = Map.of();

    private Barks() { super(new Gson(), "exile/barks"); }

    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(Barks::onTarget);
        NeoForge.EVENT_BUS.addListener(Barks::onDamage);
        NeoForge.EVENT_BUS.addListener(Barks::onDeath);
    }

    /** The lines an entity has for a moment; empty when it has none. */
    public static List<String> lines(Entity e, String moment) {
        return INSTANCE.byEntity.getOrDefault(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), Map.of())
                .getOrDefault(moment, List.of());
    }

    /** Says one of {@code speaker}'s lines for {@code moment}, if it has any. Public so GameTests and fights can call it. */
    public static boolean bark(Entity speaker, String moment) {
        List<String> lines = lines(speaker, moment);
        if (lines.isEmpty() || !(speaker.level() instanceof ServerLevel level)) return false;
        Words.say(speaker, Component.translatable(lines.get(level.random.nextInt(lines.size()))));
        return true;
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity who = e.getEntity();
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer) || lines(who, "sighted").isEmpty()) return;
        CompoundTag said = who.getPersistentData().getCompound(SAID);
        long now = who.level().getGameTime();
        if (said.contains("sighted") && now - said.getLong("sighted") < SIGHTED_AGAIN) return;
        said.putLong("sighted", now);
        who.getPersistentData().put(SAID, said);
        bark(who, "sighted");
    }

    private static void onDamage(LivingDamageEvent.Post e) {
        LivingEntity who = e.getEntity();
        if (who.level().isClientSide || !who.isAlive()) return;
        Map<String, List<String>> own = INSTANCE.byEntity.get(BuiltInRegistries.ENTITY_TYPE.getKey(who.getType()).toString());
        if (own == null) return;
        float max = who.getMaxHealth(), after = who.getHealth(), before = after + e.getNewDamage();
        CompoundTag said = who.getPersistentData().getCompound(SAID);
        for (String moment : own.keySet()) {
            if (!moment.startsWith("below_") || said.getBoolean(moment)) continue;
            float line;
            try {
                line = Integer.parseInt(moment.substring("below_".length())) / 100f * max;
            } catch (NumberFormatException ex) {
                continue;
            }
            if (before > line && after <= line) {
                said.putBoolean(moment, true);
                who.getPersistentData().put(SAID, said);
                bark(who, moment);
                return;   // one line a blow
            }
        }
    }

    private static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide) return;
        if (dead instanceof ServerPlayer && e.getSource().getEntity() instanceof LivingEntity killer) bark(killer, "slew");
        else bark(dead, "death");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Map<String, List<String>>> next = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Map<String, List<String>> own = next.computeIfAbsent(o.get("entity").getAsString(), k -> new TreeMap<>());
                o.getAsJsonObject("on").entrySet().forEach(m -> {
                    List<String> keys = own.computeIfAbsent(m.getKey(), k -> new ArrayList<>());
                    m.getValue().getAsJsonArray().forEach(k -> keys.add(k.getAsString()));
                });
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad barks {}: {}", id, ex.getMessage());
            }
        });
        byEntity = Map.copyOf(next);
    }
}
