package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The drainage plan's streams and lakes lie in land biomes, whose spawn lists hold no fish, so their water would stay
 * empty. In open water that the sky reaches ({@link SurfaceWater}) in a land biome, the spot borrows a river biome's
 * spawns for the listed categories: whatever any mod adds to rivers (vanilla salmon, Tide's river fish, Fish of
 * Thieves, Naturalist and the rest) swims in a brook or a hill lake too. Each mob's own spawn rule still decides, so a
 * Tide fish keeps to its region and its seasons. NeoForge asks the same list when it checks a chosen spawn, so the
 * borrowed entries hold through the whole pick.
 *
 * <p>Data: {@code data/<ns>/exile/water_life/*.json}, the last file read wins: {@code "categories"} (mob categories,
 * default water_ambient), {@code "skip_biomes"} (biome tags that keep their own water life: rivers, oceans, beaches)
 * and {@code "borrow"}, rules in order, each {@code {"biome", "min_temperature"?, "max_temperature"?}}: the first whose
 * temperature range holds the land biome's base temperature and whose biome is registered is borrowed.
 */
public final class WaterLife extends SimpleJsonResourceReloadListener {
    static final WaterLife INSTANCE = new WaterLife();

    private record Rule(ResourceKey<Biome> biome, float min, float max) {
    }

    private record Table(Set<MobCategory> categories, List<TagKey<Biome>> skip, List<Rule> borrow) {
        static final Table NONE = new Table(Set.of(), List.of(), List.of());
    }

    private volatile Table table = Table.NONE;

    private WaterLife() {
        super(new Gson(), "exile/water_life");
    }

    /** Called once from {@link Drainage#register}. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(WaterLife::onPotentialSpawns);
    }

    private static void onPotentialSpawns(LevelEvent.PotentialSpawns e) {
        Table t = INSTANCE.table;
        if (!t.categories().contains(e.getMobCategory()) || !(e.getLevel() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (!level.getFluidState(e.getPos()).is(FluidTags.WATER)) return;
        Holder<Biome> here = level.getBiome(e.getPos());
        for (TagKey<Biome> tag : t.skip()) {
            if (here.is(tag)) return;
        }
        if (!SurfaceWater.at(level, e.getPos())) return;
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        float temperature = here.value().getBaseTemperature();
        for (Rule r : t.borrow()) {
            if (temperature < r.min() || temperature > r.max()) continue;
            Biome river = biomes.get(r.biome());
            if (river == null) continue;   // its mod is not loaded: the next rule
            List<SpawnerData> have = e.getSpawnerDataList();
            for (SpawnerData d : river.getMobSettings().getMobs(e.getMobCategory()).unwrap()) {
                if (have.stream().noneMatch(h -> h.type == d.type)) e.addSpawnerData(d);
            }
            return;
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Table read = Table.NONE;
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            try {
                read = parse(f.getValue().getAsJsonObject());
            } catch (RuntimeException ex) {
                ExileWilderness.LOGGER.error("Water life: {} is unreadable", f.getKey(), ex);
            }
        }
        table = read;
    }

    private static Table parse(JsonObject o) {
        Set<MobCategory> categories = EnumSet.noneOf(MobCategory.class);
        if (o.has("categories")) {
            for (JsonElement c : GsonHelper.getAsJsonArray(o, "categories")) {
                categories.add(MobCategory.valueOf(c.getAsString().toUpperCase(Locale.ROOT)));
            }
        } else {
            categories.add(MobCategory.WATER_AMBIENT);
        }
        List<TagKey<Biome>> skip = new ArrayList<>();
        if (o.has("skip_biomes")) {
            for (JsonElement s : GsonHelper.getAsJsonArray(o, "skip_biomes")) {
                skip.add(TagKey.create(Registries.BIOME, ResourceLocation.parse(s.getAsString().replaceFirst("^#", ""))));
            }
        }
        List<Rule> borrow = new ArrayList<>();
        for (JsonElement el : GsonHelper.getAsJsonArray(o, "borrow")) {
            JsonObject r = el.getAsJsonObject();
            borrow.add(new Rule(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(GsonHelper.getAsString(r, "biome"))),
                    GsonHelper.getAsFloat(r, "min_temperature", Float.NEGATIVE_INFINITY),
                    GsonHelper.getAsFloat(r, "max_temperature", Float.POSITIVE_INFINITY)));
        }
        return new Table(Set.copyOf(categories), List.copyOf(skip), List.copyOf(borrow));
    }
}
