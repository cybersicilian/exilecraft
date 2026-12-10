package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.LevelBands;
import com.cybersicilian.exile.rules.LevelBands.Band;
import com.cybersicilian.exile.rules.LevelBands.Scope;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Monster level bands, from {@code data/<ns>/exile/mob_levels/*.json}:
 * <pre>{ "bands": [
 *   { "dimension": "aether:the_aether", "levels": [36, 45] },
 *   { "structure": "aether:silver_dungeon", "levels": [45, 55] },
 *   { "biome": "#minecraft:is_ocean", "act": 3 },
 *   { "ring": "frontier", "levels": [18, 35] },
 *   { "entity": "mowziesmobs:frostmaw", "levels": [36, 45] } ] }</pre>
 * Each band names exactly one of entity, structure, biome, ring or dimension (ids, or {@code #tags} for entity,
 * structure and biome; a ring by name, {@code { "ring": "frontier", "levels": [18, 35] }}), and either {@code levels}
 * or an {@code act} (that act's band in {@code Scaling.ACT_BANDS}). The place comes first and a structure is a floor
 * ({@link LevelBands#pick}). {@code ledger.json} is generated from the ledger's "level band A-B" mob rows
 * by {@code tools/progression/build.py}; hand-written files hold the places.
 */
public final class MobLevelTable extends SimpleJsonResourceReloadListener {
    public static final MobLevelTable INSTANCE = new MobLevelTable();

    private volatile List<Band> bands = List.of();

    private MobLevelTable() { super(new Gson(), "exile/mob_levels"); }

    public List<Band> bands() { return bands; }

    /** The band for this creature where it stands, or empty when no band names it or its place. */
    public Optional<Band> bandFor(Entity mob, ServerLevel level, BlockPos pos) {
        return bandFor(bands, mob, level, pos);
    }

    /** {@link #bandFor} over a given list (GameTests pass their own). */
    public static Optional<Band> bandFor(List<Band> bands, Entity mob, ServerLevel level, BlockPos pos) {
        if (bands.isEmpty()) return Optional.empty();
        Holder<Biome> biome = level.getBiome(pos);
        String ring = ExileServices.ring(level, pos);
        List<Holder<Structure>> here = structuresAt(level, pos);
        return LevelBands.pick(bands, b -> switch (b.scope()) {
            case ENTITY -> isEntity(mob.getType(), b.key());
            case STRUCTURE -> inStructure(here, b.key());
            case BIOME -> isBiome(biome, b.key());
            case RING -> b.key().equals(ring);
            case DIMENSION -> level.dimension().location().toString().equals(b.key());
        });
    }

    /**
     * The structures whose pieces hold the place, found once per ask: with a band for every ledger structure, asking the
     * structure manager per band would cost hundreds of lookups a spawn.
     */
    private static List<Holder<Structure>> structuresAt(ServerLevel level, BlockPos pos) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Holder<Structure>> out = new ArrayList<>();
        for (Structure s : level.structureManager().getAllStructuresAt(pos).keySet()) {
            if (level.structureManager().getStructureWithPieceAt(pos, s).isValid()) out.add(registry.wrapAsHolder(s));
        }
        return out;
    }

    private static boolean isEntity(EntityType<?> type, String key) {
        if (key.startsWith("#")) return type.is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(key.substring(1))));
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals(key);
    }

    private static boolean isBiome(Holder<Biome> biome, String key) {
        if (key.startsWith("#")) return biome.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(key.substring(1))));
        return biome.unwrapKey().map(k -> k.location().toString().equals(key)).orElse(false);
    }

    private static boolean inStructure(List<Holder<Structure>> here, String key) {
        if (here.isEmpty()) return false;
        if (key.startsWith("#")) {
            TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, ResourceLocation.parse(key.substring(1)));
            return here.stream().anyMatch(h -> h.is(tag));
        }
        ResourceLocation id = ResourceLocation.parse(key);
        return here.stream().anyMatch(h -> h.is(id));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Band> loaded = new ArrayList<>();
        files.forEach((file, json) -> {
            JsonArray list = GsonHelper.getAsJsonArray(json.getAsJsonObject(), "bands", new JsonArray());
            for (JsonElement e : list) {
                try {
                    loaded.add(parse(e.getAsJsonObject()));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad mob level band in {}: {} ({})", file, e, ex.getMessage());
                }
            }
        });
        bands = List.copyOf(loaded);
        ExileCore.LOGGER.info("Exile Core: {} mob level bands", bands.size());
    }

    static Band parse(JsonObject o) {
        Scope scope = null;
        String key = null;
        for (Scope s : Scope.values()) {
            String field = s.name().toLowerCase(java.util.Locale.ROOT);
            if (!o.has(field)) continue;
            if (scope != null) throw new IllegalArgumentException("names both " + scope + " and " + s);
            scope = s;
            key = GsonHelper.getAsString(o, field);
        }
        if (scope == null) throw new IllegalArgumentException("names no entity, structure, biome, ring or dimension");
        if (o.has("act")) return Band.ofAct(scope, key, GsonHelper.getAsInt(o, "act"));
        JsonArray lv = GsonHelper.getAsJsonArray(o, "levels");
        return new Band(scope, key, lv.get(0).getAsInt(), lv.get(lv.size() - 1).getAsInt());
    }
}
