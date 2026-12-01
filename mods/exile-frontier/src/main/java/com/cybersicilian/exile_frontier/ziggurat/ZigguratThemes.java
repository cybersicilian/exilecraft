package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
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
import net.minecraft.world.entity.EntityType;

/**
 * The ziggurat's floor themes, DCSS-style: each floor wakes one theme's monsters. Data in
 * {@code data/<namespace>/exile/ziggurat_themes/<name>.json}: {@code min_floor}, {@code max_floor}, {@code weight},
 * {@code monsters} (weighted entity ids) and an optional {@code champion} for floors 9, 18 and 27. Ids a pack
 * lacks are skipped, so a theme may name optional mods' monsters; a theme left with none is dropped. The theme's
 * name is the lang key {@code ziggurat_theme.<namespace>.<name>}.
 */
public final class ZigguratThemes extends SimpleJsonResourceReloadListener {
    public static final ZigguratThemes INSTANCE = new ZigguratThemes();

    record Entry(ResourceLocation entity, int weight) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("entity").forGetter(Entry::entity),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Entry::weight)
        ).apply(i, Entry::new));
    }

    record File(int minFloor, int maxFloor, int weight, List<Entry> monsters, Optional<ResourceLocation> champion) {
        static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 27).optionalFieldOf("min_floor", 1).forGetter(File::minFloor),
                Codec.intRange(1, 27).optionalFieldOf("max_floor", 27).forGetter(File::maxFloor),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 10).forGetter(File::weight),
                Entry.CODEC.listOf().fieldOf("monsters").forGetter(File::monsters),
                ResourceLocation.CODEC.optionalFieldOf("champion").forGetter(File::champion)
        ).apply(i, File::new));
    }

    /** A loaded theme: its id (for its name), floors, weight, roster and champion (null for none). */
    public record Theme(ResourceLocation id, int minFloor, int maxFloor, int weight, List<EntityType<?>> monsters,
                        List<Integer> weights, EntityType<?> champion) {
        /** A weighted pick from the roster. */
        EntityType<?> pick(RandomSource random) {
            int total = weights.stream().mapToInt(Integer::intValue).sum();
            int roll = random.nextInt(total);
            for (int i = 0; i < monsters.size(); i++) {
                roll -= weights.get(i);
                if (roll < 0) {
                    return monsters.get(i);
                }
            }
            return monsters.get(0);
        }

        String langKey() {
            return "ziggurat_theme." + id.getNamespace() + "." + id.getPath();
        }
    }

    /** Used when no theme loads at all: the restless dead. */
    private static final Theme FALLBACK = new Theme(ExileFrontier.id("restless_dead"), 1, 27, 1,
            List.of(EntityType.HUSK, EntityType.SKELETON), List.of(1, 1), EntityType.WITHER_SKELETON);

    private volatile List<Theme> themes = List.of();

    private ZigguratThemes() {
        super(new GsonBuilder().create(), "exile/ziggurat_themes");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Theme> loaded = new ArrayList<>();
        files.forEach((id, json) -> File.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(e -> ExileFrontier.LOG.error("Ziggurat theme {} is invalid: {}", id, e))
                .ifPresent(f -> {
                    List<EntityType<?>> types = new ArrayList<>();
                    List<Integer> weights = new ArrayList<>();
                    for (Entry e : f.monsters()) {
                        if (BuiltInRegistries.ENTITY_TYPE.containsKey(e.entity())) {
                            types.add(BuiltInRegistries.ENTITY_TYPE.get(e.entity()));
                            weights.add(e.weight());
                        }
                    }
                    EntityType<?> champ = f.champion().filter(BuiltInRegistries.ENTITY_TYPE::containsKey)
                            .<EntityType<?>>map(BuiltInRegistries.ENTITY_TYPE::get).orElse(null);
                    if (!types.isEmpty()) {
                        loaded.add(new Theme(id, f.minFloor(), f.maxFloor(), f.weight(), List.copyOf(types),
                                List.copyOf(weights), champ));
                    }
                }));
        loaded.sort((a, b) -> a.id().compareTo(b.id()));
        themes = List.copyOf(loaded);
        ExileFrontier.LOG.info("Loaded {} ziggurat themes", loaded.size());
    }

    /** The theme a floor wakes with: a weighted draw from the ziggurat's seed among those allowed on the floor. */
    Theme forFloor(long seed, int floor) {
        List<Theme> fit = themes.stream().filter(t -> floor >= t.minFloor() && floor <= t.maxFloor()).toList();
        if (fit.isEmpty()) {
            return FALLBACK;
        }
        RandomSource rnd = RandomSource.create(seed ^ (floor * 0x9E3779B97F4A7C15L));
        int total = fit.stream().mapToInt(Theme::weight).sum();
        int roll = rnd.nextInt(total);
        for (Theme t : fit) {
            roll -= t.weight();
            if (roll < 0) {
                return t;
            }
        }
        return fit.get(0);
    }
}
