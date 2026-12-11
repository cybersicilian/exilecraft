package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * The blueprints ({@code data/<ns>/command_blueprints/}) and town layouts ({@code data/<ns>/command_town_layouts/})
 * towns grow from (#2508). A layout lists slots in order, each a blueprint and a growth tier, the Peoples cultures
 * whose towns use it (a layout naming none serves a town whose culture has no layout of its own) and the biomes it
 * suits (Millénaire's {@code biome_tags}, ids or {@code #tags}; #2535). Also the growth rules'
 * {@link VillageGrowth.Catalogue}, whole or kept to an act ({@link #upTo}).
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class Blueprints implements VillageGrowth.Catalogue {
    private static final Logger LOG = LogUtils.getLogger();
    public static final Blueprints INSTANCE = new Blueprints();

    /** A layout: its id, weight among its culture's layouts, the cultures it serves, the biomes it suits, and the growth layout. */
    public record Layout(ResourceLocation id, int weight, Set<String> peoples, Set<String> biomes, VillageGrowth.Layout growth) {
        /** Whether one of its biomes is the one {@code biome} answers for (an id or {@code #tag} in, true when it names it). */
        public boolean suits(Predicate<String> biome) {
            for (String b : biomes) if (biome.test(b)) return true;
            return false;
        }
    }

    private volatile Map<ResourceLocation, Blueprint> blueprints = Map.of();
    private volatile Map<ResourceLocation, Layout> layouts = Map.of();
    private final VillageGrowth.Catalogue whole = catalogue(this::get, Integer.MAX_VALUE);

    private final SimpleJsonResourceReloadListener blueprintFiles = new Listener("command_blueprints", files -> {
        Map<ResourceLocation, Blueprint> next = new LinkedHashMap<>();
        files.forEach((rl, json) -> {
            try {
                next.put(rl, Blueprint.parse(rl, json.getAsJsonObject()));
            } catch (RuntimeException e) {
                LOG.error("Blueprint {} skipped: {}", rl, e.getMessage());
            }
        });
        blueprints = Map.copyOf(next);
        StageSteps.forget(); // their structures may have changed with the data
        LOG.info("Town growth: {} blueprints", next.size());
    });

    private final SimpleJsonResourceReloadListener layoutFiles = new Listener("command_town_layouts", files -> {
        Map<ResourceLocation, Layout> next = new LinkedHashMap<>();
        files.forEach((rl, json) -> {
            try {
                next.put(rl, layout(rl, json.getAsJsonObject()));
            } catch (RuntimeException e) {
                LOG.error("Town layout {} skipped: {}", rl, e.getMessage());
            }
        });
        layouts = Map.copyOf(borrow(next));
    });

    private Blueprints() {
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE.blueprintFiles);
        e.addListener(INSTANCE.layoutFiles);
    }

    /** A blueprint by id: the pack's, else a town's captured copy ({@link TownTemplates}, #3188). */
    public Optional<Blueprint> get(ResourceLocation id) {
        Blueprint bp = blueprints.get(id);
        return bp != null ? Optional.of(bp) : TownTemplates.find(id);
    }

    /** Every loaded blueprint. */
    public Collection<Blueprint> all() {
        return blueprints.values();
    }

    public Optional<Blueprint> get(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : get(rl);
    }

    public Optional<Layout> layout(ResourceLocation id) {
        return Optional.ofNullable(layouts.get(id));
    }

    /**
     * The layout a town of {@code culture} grows by, drawn by weight from {@code seed} (a town keeps its first draw):
     * one of its culture's, else one naming no culture, else none; among those, one suiting the hall's biome when any
     * does (#2535), so a town in the snow does not draw a desert plan.
     */
    public Optional<Layout> layoutFor(String culture, Predicate<String> biome, long seed) {
        return choose(layouts.values(), culture, biome, seed, List.of());
    }

    /**
     * As {@link #layoutFor(String, Predicate, long)}, among the suited layouts keeping to the first of {@code styles}
     * (a people's preferred styles, {@link PeopleStyles}, #3339) that has any; the biome still rules.
     */
    public Optional<Layout> layoutFor(String culture, Predicate<String> biome, long seed, List<String> styles) {
        return choose(layouts.values(), culture, biome, seed, styles);
    }

    /** {@link #layoutFor} over given layouts (GameTests pass their own). */
    public static Optional<Layout> choose(Collection<Layout> all, String culture, Predicate<String> biome, long seed) {
        return choose(all, culture, biome, seed, List.of());
    }

    /** {@link #choose(Collection, String, Predicate, long)}, preferring {@code styles} in order among the suited layouts. */
    public static Optional<Layout> choose(Collection<Layout> all, String culture, Predicate<String> biome, long seed,
                                          List<String> styles) {
        List<Layout> mine = new ArrayList<>(), any = new ArrayList<>();
        for (Layout l : all) {
            if (l.peoples().contains(culture)) mine.add(l);
            else if (l.peoples().isEmpty()) any.add(l);
        }
        List<Layout> from = mine.isEmpty() ? any : mine;
        List<Layout> suited = new ArrayList<>();
        for (Layout l : from) if (l.suits(biome)) suited.add(l);
        if (!suited.isEmpty()) from = suited;
        for (String style : styles) {   // the people's own look, where the ground allows it (#3339)
            List<Layout> theirs = new ArrayList<>();
            for (Layout l : from) if (style(l.id()).equals(style)) theirs.add(l);
            if (!theirs.isEmpty()) {
                from = theirs;
                break;
            }
        }
        if (from.isEmpty()) return Optional.empty();
        from.sort(Comparator.comparing(l -> l.id().toString()));
        long total = from.stream().mapToLong(l -> Math.max(1, l.weight())).sum();
        long roll = Math.floorMod(new java.util.SplittableRandom(seed).nextLong(), total);
        for (Layout l : from) {
            roll -= Math.max(1, l.weight());
            if (roll < 0) return Optional.of(l);
        }
        return Optional.of(from.get(from.size() - 1));
    }

    /** Whether a biome is the one an id or {@code #tag} names: the test {@link Layout#suits} asks. */
    public static Predicate<String> biome(Holder<Biome> biome) {
        return key -> {
            if (key.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(key.substring(1));
                return tag != null && biome.is(TagKey.create(Registries.BIOME, tag));
            }
            return biome.unwrapKey().map(k -> k.location().toString().equals(key)).orElse(false);
        };
    }

    @Override
    public List<String> variants(String blueprint) {
        return whole.variants(blueprint);
    }

    @Override
    public Optional<VillageGrowth.Stage> stage(String blueprint, String variant, int stage) {
        return whole.stage(blueprint, variant, stage);
    }

    /** The catalogue as a town of {@code act} sees it: no stage past its act (#2535). */
    public VillageGrowth.Catalogue upTo(int act) {
        return catalogue(this::get, act);
    }

    /**
     * Growth's catalogue over {@code lookup}, keeping to {@code act}: a stage past it is not there, and a variant whose
     * first stage is past it is not offered, so a town never starts, or upgrades into, blocks a player there cannot
     * have yet.
     */
    public static VillageGrowth.Catalogue catalogue(Function<String, Optional<Blueprint>> lookup, int act) {
        return new VillageGrowth.Catalogue() {
            @Override
            public List<String> variants(String blueprint) {
                return lookup.apply(blueprint).map(b -> b.variants().stream()
                        .filter(v -> v.stage(0).filter(s -> s.act() <= act).isPresent())
                        .map(Blueprint.Variant::name).toList()).orElse(List.of());
            }

            @Override
            public Optional<VillageGrowth.Stage> stage(String blueprint, String variant, int stage) {
                return lookup.apply(blueprint).flatMap(b -> b.variant(variant)
                        .flatMap(v -> v.stage(stage).filter(s -> s.act() <= act).map(s -> b.growth(v, s))));
            }
        };
    }

    private static Layout layout(ResourceLocation id, JsonObject o) {
        List<VillageGrowth.Slot> slots = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("slots")) {
            JsonObject s = e.getAsJsonObject();
            VillageGrowth.Tier tier = VillageGrowth.Tier.of(s.get("tier").getAsString())
                    .orElseThrow(() -> new IllegalArgumentException("unknown tier " + s.get("tier")));
            slots.add(new VillageGrowth.Slot(s.get("blueprint").getAsString(), tier, Blueprint.intOr(s, "priority", 0)));
        }
        // "never" names building ids within the layout's style; growth compares whole blueprint ids.
        String ns = id.getNamespace(), style = Blueprint.str(o, "style", "");
        Set<String> never = new java.util.HashSet<>();
        for (String n : Blueprint.strings(o, "never")) never.add(n.contains(":") ? n : ns + ":" + (style.isEmpty() ? n : style + "/" + n));
        return new Layout(id, Blueprint.intOr(o, "weight", 1), Blueprint.strings(o, "peoples"), Blueprint.strings(o, "biome_tags"),
                new VillageGrowth.Layout(List.copyOf(slots), Set.copyOf(never), Blueprint.intOr(o, "max_constructions", 1)));
    }

    /**
     * Buildings no converted layout names, though their plans came over with the rest (Ian 2026-12-11, "we need more
     * variety in villager structures"): each style's own, offered to every town of that style as an extra.
     */
    static final Map<String, List<String>> UNUSED = Map.of(
            "mayan", List.of("mayanbakery", "mayanballcourt"),
            "indian", List.of("guesthouse", "armyforge"));

    /**
     * Every layout also borrows, as {@link VillageGrowth.Tier#EXTRA} slots, the buildings its sister layouts of the same
     * style raise and it does not (a farming village that grows big enough builds the watchtower its style's military
     * villages have), and its style's {@link #UNUSED} buildings; never a centre building (another hall), and never one
     * its own {@code never} list refuses. So two towns of one style and layout grow apart, and every plan a style has
     * stands somewhere. Done here, not in the converted data, so regenerating the layouts keeps it.
     */
    static Map<ResourceLocation, Layout> borrow(Map<ResourceLocation, Layout> all) {
        Map<String, java.util.Set<String>> byStyle = new java.util.HashMap<>();
        java.util.Set<String> centres = new java.util.HashSet<>();
        for (Layout l : all.values()) {
            for (VillageGrowth.Slot s : l.growth().slots()) {
                if (s.tier() == VillageGrowth.Tier.CENTRE) centres.add(s.blueprint());
                else byStyle.computeIfAbsent(style(l.id()), k -> new java.util.TreeSet<>()).add(s.blueprint());
            }
        }
        Map<ResourceLocation, Layout> out = new LinkedHashMap<>();
        for (Layout l : all.values()) {
            String style = style(l.id());
            java.util.Set<String> mine = new java.util.HashSet<>();
            for (VillageGrowth.Slot s : l.growth().slots()) mine.add(s.blueprint());
            java.util.Set<String> lend = new java.util.TreeSet<>(byStyle.getOrDefault(style, java.util.Set.of()));
            for (String u : UNUSED.getOrDefault(style, List.of())) lend.add(l.id().getNamespace() + ":" + style + "/" + u);
            List<VillageGrowth.Slot> slots = new ArrayList<>(l.growth().slots());
            for (String b : lend) {
                if (mine.contains(b) || centres.contains(b) || l.growth().never().contains(b)) continue;
                slots.add(new VillageGrowth.Slot(b, VillageGrowth.Tier.EXTRA, 0));
            }
            out.put(l.id(), new Layout(l.id(), l.weight(), l.peoples(), l.biomes(),
                    new VillageGrowth.Layout(List.copyOf(slots), l.growth().never(), l.growth().maxConstructions())));
        }
        return out;
    }

    /** A layout's style: the folder its file is in ({@code norman/agricole} is Norman). */
    static String style(ResourceLocation layout) {
        String p = layout.getPath();
        int slash = p.indexOf('/');
        return slash < 0 ? "" : p.substring(0, slash);
    }

    /** A JSON folder handed to a parser on each reload. */
    private static final class Listener extends SimpleJsonResourceReloadListener {
        private final java.util.function.Consumer<Map<ResourceLocation, JsonElement>> sink;

        Listener(String folder, java.util.function.Consumer<Map<ResourceLocation, JsonElement>> sink) {
            super(new Gson(), folder);
            this.sink = sink;
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            sink.accept(files);
        }
    }
}
