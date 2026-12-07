package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * The blueprints ({@code data/<ns>/command_blueprints/}) and town layouts ({@code data/<ns>/command_town_layouts/})
 * towns grow from (#2508). A layout lists slots in order, each a blueprint and a growth tier, and the Peoples cultures
 * whose towns use it; a layout naming none serves a town whose culture has no layout of its own. Also the growth
 * rules' {@link VillageGrowth.Catalogue}.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class Blueprints implements VillageGrowth.Catalogue {
    private static final Logger LOG = LogUtils.getLogger();
    public static final Blueprints INSTANCE = new Blueprints();

    /** A layout: its id, weight among its culture's layouts, the cultures it serves, and the growth layout. */
    public record Layout(ResourceLocation id, int weight, Set<String> peoples, VillageGrowth.Layout growth) {
    }

    private volatile Map<ResourceLocation, Blueprint> blueprints = Map.of();
    private volatile Map<ResourceLocation, Layout> layouts = Map.of();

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
        layouts = Map.copyOf(next);
    });

    private Blueprints() {
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE.blueprintFiles);
        e.addListener(INSTANCE.layoutFiles);
    }

    public Optional<Blueprint> get(ResourceLocation id) {
        return Optional.ofNullable(blueprints.get(id));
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
     * one of its culture's, else one naming no culture, else none.
     */
    public Optional<Layout> layoutFor(String culture, long seed) {
        List<Layout> mine = new ArrayList<>(), any = new ArrayList<>();
        for (Layout l : layouts.values()) {
            if (l.peoples().contains(culture)) mine.add(l);
            else if (l.peoples().isEmpty()) any.add(l);
        }
        List<Layout> from = mine.isEmpty() ? any : mine;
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

    @Override
    public List<String> variants(String blueprint) {
        return get(blueprint).map(b -> b.variants().stream().map(Blueprint.Variant::name).toList()).orElse(List.of());
    }

    @Override
    public Optional<VillageGrowth.Stage> stage(String blueprint, String variant, int stage) {
        return get(blueprint).flatMap(b -> b.variant(variant).flatMap(v -> v.stage(stage).map(s -> b.growth(v, s))));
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
        return new Layout(id, Blueprint.intOr(o, "weight", 1), Blueprint.strings(o, "peoples"),
                new VillageGrowth.Layout(List.copyOf(slots), Set.copyOf(never), Blueprint.intOr(o, "max_constructions", 1)));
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
