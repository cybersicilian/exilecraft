package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * Where and when a mob's natural spawns may happen, beyond its biome list (#2184). Each file under
 * {@code data/<ns>/exile/spawn_rules/} holds {@code "rules"}: {@code {"entity", "biomes"?, "min_y"?, "max_y"?,
 * "weather"?}}. A rule speaks for its entity inside its biomes (a biome id or {@code #tag}; everywhere when left out):
 * there a natural or world-generation spawn goes ahead only when one of the entity's rules for that spot holds (its
 * height band, and its weather over the spot by {@link Sky}). Outside every rule's biomes nothing changes, so a mob can
 * be held to the deep Foxfire Hollows or to sandstorms in the desert and still spawn as its mod says elsewhere. Spawn
 * eggs, spawners and commands are never held.
 */
public final class SpawnRules extends SimpleJsonResourceReloadListener {
    public static final SpawnRules INSTANCE = new SpawnRules();

    /** The weather a rule asks for over the spawn spot. */
    public enum Weather {
        CLEAR, RAIN, THUNDER, SANDSTORM, SNOWSTORM;

        boolean holds(ServerLevel level, BlockPos pos) {
            return switch (this) {
                case CLEAR -> !Sky.precipitating(level, pos) && Sky.whiteoutAt(level, pos) == null;
                case RAIN -> Sky.precipitating(level, pos);
                case THUNDER -> Sky.thunderingAt(level, pos);
                case SANDSTORM -> whiteout(level, pos, Storm.Kind.SANDSTORM);
                case SNOWSTORM -> whiteout(level, pos, Storm.Kind.SNOWSTORM);
            };
        }

        private static boolean whiteout(ServerLevel level, BlockPos pos, Storm.Kind kind) {
            Storm s = Sky.whiteoutAt(level, pos);
            return s != null && s.kind() == kind;
        }
    }

    /** One rule: where it speaks ({@code biome} or {@code biomes}, both null for everywhere) and what must hold there. */
    public record Rule(ResourceLocation biome, TagKey<Biome> biomes, int minY, int maxY, Optional<Weather> weather) {
        boolean speaksAt(Holder<Biome> here) {
            if (biomes != null) return here.is(biomes);
            return biome == null || here.is(biome);
        }

        boolean holds(ServerLevel level, BlockPos pos) {
            return pos.getY() >= minY && pos.getY() <= maxY && weather.map(w -> w.holds(level, pos)).orElse(true);
        }
    }

    private volatile Map<EntityType<?>, List<Rule>> rules = Map.of();

    private SpawnRules() { super(new Gson(), "exile/spawn_rules"); }

    /** Called once from {@link FiniteWorld#init}. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(SpawnRules::onPosition);
    }

    /** May {@code type} spawn naturally at {@code pos} by its rules (true when none speaks there)? */
    public static boolean allows(EntityType<?> type, ServerLevel level, BlockPos pos) {
        List<Rule> own = INSTANCE.rules.get(type);
        if (own == null) return true;
        Holder<Biome> here = level.getBiome(pos);
        boolean spoken = false;
        for (Rule r : own) {
            if (!r.speaksAt(here)) continue;
            if (r.holds(level, pos)) return true;
            spoken = true;
        }
        return !spoken;
    }

    private static void onPosition(MobSpawnEvent.PositionCheck e) {
        MobSpawnType why = e.getSpawnType();
        if (why != MobSpawnType.NATURAL && why != MobSpawnType.CHUNK_GENERATION) return;
        BlockPos pos = BlockPos.containing(e.getX(), e.getY(), e.getZ());
        if (!allows(e.getEntity().getType(), e.getLevel().getLevel(), pos)) e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<EntityType<?>, List<Rule>> read = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                for (JsonElement el : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "rules")) {
                    JsonObject o = el.getAsJsonObject();
                    ResourceLocation id = ResourceLocation.parse(GsonHelper.getAsString(o, "entity"));
                    Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
                    if (type.isEmpty()) continue;   // its mod is not loaded
                    String where = GsonHelper.getAsString(o, "biomes", "");
                    TagKey<Biome> tag = where.startsWith("#")
                            ? TagKey.create(Registries.BIOME, ResourceLocation.parse(where.substring(1))) : null;
                    ResourceLocation biome = where.isEmpty() || tag != null ? null : ResourceLocation.parse(where);
                    Optional<Weather> weather = o.has("weather")
                            ? Optional.of(Weather.valueOf(GsonHelper.getAsString(o, "weather").toUpperCase(Locale.ROOT)))
                            : Optional.empty();
                    read.computeIfAbsent(type.get(), t -> new ArrayList<>()).add(new Rule(biome, tag,
                            GsonHelper.getAsInt(o, "min_y", Integer.MIN_VALUE), GsonHelper.getAsInt(o, "max_y", Integer.MAX_VALUE), weather));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad spawn rules file {}: {}", file, ex.getMessage());
            }
        });
        read.replaceAll((t, l) -> List.copyOf(l));
        rules = Map.copyOf(read);
    }
}
