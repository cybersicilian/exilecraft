package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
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
 * {@code monsters} (weighted entity ids, each with an optional {@code min_floor} of its own, so a roster deepens as
 * the climb passes the acts its monsters belong to) and an optional {@code champion} for floors 9, 18 and 27, or
 * {@code champions} (entity ids with a {@code min_floor}: the deepest one the floor has reached is crowned). Ids a
 * pack lacks are skipped, so a theme may name optional mods' monsters; a theme left with none is dropped. The theme's
 * name is the lang key {@code ziggurat_theme.<namespace>.<name>}.
 */
public final class ZigguratThemes extends SimpleJsonResourceReloadListener {
    public static final ZigguratThemes INSTANCE = new ZigguratThemes();

    record Entry(ResourceLocation entity, int weight, int minFloor) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("entity").forGetter(Entry::entity),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Entry::weight),
                Codec.intRange(1, 27).optionalFieldOf("min_floor", 1).forGetter(Entry::minFloor)
        ).apply(i, Entry::new));
    }

    record File(int minFloor, int maxFloor, int weight, List<Entry> monsters, Optional<ResourceLocation> champion,
                List<Entry> champions) {
        static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 27).optionalFieldOf("min_floor", 1).forGetter(File::minFloor),
                Codec.intRange(1, 27).optionalFieldOf("max_floor", 27).forGetter(File::maxFloor),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 10).forGetter(File::weight),
                Entry.CODEC.listOf().fieldOf("monsters").forGetter(File::monsters),
                ResourceLocation.CODEC.optionalFieldOf("champion").forGetter(File::champion),
                Entry.CODEC.listOf().optionalFieldOf("champions", List.of()).forGetter(File::champions)
        ).apply(i, File::new));
    }

    /** One loaded roster line: a monster, its weight and the first floor it rises on. */
    public record Pick(EntityType<?> type, int weight, int from) {
    }

    /** A loaded theme: its id (for its name), floors, weight, roster and champions (by first floor, ascending). */
    public record Theme(ResourceLocation id, int minFloor, int maxFloor, int weight, List<Pick> monsters,
                        List<Pick> champions) {
        /** A weighted pick from the roster lines the floor has reached (the whole roster if it has reached none). */
        EntityType<?> pick(RandomSource random, int floor) {
            List<Pick> fit = monsters.stream().filter(m -> m.from() <= floor).toList();
            List<Pick> from = fit.isEmpty() ? monsters : fit;
            int total = from.stream().mapToInt(Pick::weight).sum();
            int roll = random.nextInt(total);
            for (Pick m : from) {
                roll -= m.weight();
                if (roll < 0) {
                    return m.type();
                }
            }
            return from.get(0).type();
        }

        /** The champion crowned on this floor: the deepest one it has reached, or null for none. */
        EntityType<?> champion(int floor) {
            EntityType<?> best = null;
            for (Pick c : champions) {
                if (c.from() <= floor) {
                    best = c.type();
                }
            }
            return best;
        }

        String langKey() {
            return "ziggurat_theme." + id.getNamespace() + "." + id.getPath();
        }
    }

    /** Used when no theme loads at all: the restless dead. */
    private static final Theme FALLBACK = new Theme(ExileFrontier.id("restless_dead"), 1, 27, 1,
            List.of(new Pick(EntityType.HUSK, 1, 1), new Pick(EntityType.SKELETON, 1, 1)),
            List.of(new Pick(EntityType.WITHER_SKELETON, 1, 1)));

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
                    List<Pick> monsters = known(f.monsters());
                    List<Entry> crowns = new ArrayList<>(f.champions());
                    f.champion().ifPresent(c -> crowns.add(new Entry(c, 1, 1)));
                    List<Pick> champions = new ArrayList<>(known(crowns));
                    champions.sort(Comparator.comparingInt(Pick::from));
                    if (!monsters.isEmpty()) {
                        loaded.add(new Theme(id, f.minFloor(), f.maxFloor(), f.weight(), monsters,
                                List.copyOf(champions)));
                    }
                }));
        loaded.sort((a, b) -> a.id().compareTo(b.id()));
        themes = List.copyOf(loaded);
        ExileFrontier.LOG.info("Loaded {} ziggurat themes", loaded.size());
    }

    /** The entries whose entity this pack has, resolved; the rest are skipped. */
    private static List<Pick> known(List<Entry> entries) {
        List<Pick> out = new ArrayList<>();
        for (Entry e : entries) {
            if (BuiltInRegistries.ENTITY_TYPE.containsKey(e.entity())) {
                out.add(new Pick(BuiltInRegistries.ENTITY_TYPE.get(e.entity()), e.weight(), e.minFloor()));
            }
        }
        return List.copyOf(out);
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
