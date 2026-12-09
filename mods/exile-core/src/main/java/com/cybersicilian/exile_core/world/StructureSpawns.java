package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Natural spawns added inside structures, on top of what the place already spawns (Ian 2026-12-08: no spawners, yet
 * mineshafts keep their cave spiders and every other mob). A structure's own spawn override replaces its whole list;
 * this only adds. Each file under {@code data/<ns>/exile/structure_spawns/} holds {@code "spawns"}:
 * {@code {"structures": "#tag" | id, "category": "monster", "entity", "weight", "min_count", "max_count"}}. Inside a
 * piece of a named structure the entity joins that category's list, so the pick is by weight among everything there.
 */
public final class StructureSpawns extends SimpleJsonResourceReloadListener {
    static final StructureSpawns INSTANCE = new StructureSpawns();

    /** One addition: where (a structure tag, or one structure) and the spawn entry, built once so the list holds it. */
    private record Spawn(TagKey<Structure> tag, ResourceLocation structure, SpawnerData data) {
        boolean inside(ServerLevel level, BlockPos pos) {
            if (tag != null) return level.structureManager().getStructureWithPieceAt(pos, tag).isValid();
            Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(structure);
            return s != null && level.structureManager().getStructureWithPieceAt(pos, s).isValid();
        }
    }

    private volatile Map<MobCategory, List<Spawn>> spawns = Map.of();

    private StructureSpawns() { super(new Gson(), "exile/structure_spawns"); }

    /** Called once from {@link FiniteWorld#init}. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(StructureSpawns::onPotentialSpawns);
    }

    private static void onPotentialSpawns(LevelEvent.PotentialSpawns e) {
        List<Spawn> own = INSTANCE.spawns.get(e.getMobCategory());
        if (own == null || !(e.getLevel() instanceof ServerLevel level)) return;
        for (Spawn s : own) {
            if (s.inside(level, e.getPos())) e.addSpawnerData(s.data());
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<MobCategory, List<Spawn>> read = new EnumMap<>(MobCategory.class);
        files.forEach((file, json) -> {
            try {
                for (JsonElement el : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "spawns")) {
                    JsonObject o = el.getAsJsonObject();
                    ResourceLocation id = ResourceLocation.parse(GsonHelper.getAsString(o, "entity"));
                    var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
                    if (type.isEmpty()) continue;   // its mod is not loaded
                    String where = GsonHelper.getAsString(o, "structures");
                    boolean isTag = where.startsWith("#");
                    TagKey<Structure> tag = isTag
                            ? TagKey.create(Registries.STRUCTURE, ResourceLocation.parse(where.substring(1))) : null;
                    MobCategory category = MobCategory.valueOf(
                            GsonHelper.getAsString(o, "category", "monster").toUpperCase(Locale.ROOT));
                    SpawnerData data = new SpawnerData(type.get(), GsonHelper.getAsInt(o, "weight"),
                            GsonHelper.getAsInt(o, "min_count", 1), GsonHelper.getAsInt(o, "max_count", 1));
                    read.computeIfAbsent(category, c -> new ArrayList<>())
                            .add(new Spawn(tag, isTag ? null : ResourceLocation.parse(where), data));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad structure spawns file {}: {}", file, ex.getMessage());
            }
        });
        read.replaceAll((c, l) -> List.copyOf(l));
        spawns = Map.copyOf(read);
    }
}
