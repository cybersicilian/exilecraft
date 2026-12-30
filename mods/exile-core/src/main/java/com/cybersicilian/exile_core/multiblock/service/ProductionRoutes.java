package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Routes own no machine inventories. Reloading a pack replaces the complete immutable host index. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class ProductionRoutes extends SimpleJsonResourceReloadListener {
    private ProductionRoutes() { super(new Gson(), "exile/production_routes"); }
    @SubscribeEvent public static void register(AddReloadListenerEvent event) {
        event.addListener(new ProductionRoutes());
    }

    enum Kind { PRODUCT, AURA, REPAIR, CHARGE, SERVICE }
    record Stock(Item item, int count) {}
    record Route(String id, java.util.UUID revision, String name, int act, List<List<ResourceLocation>> steps,
                 Stock feed, Stock extra, Kind kind, Stock product, ResourceLocation effect,
                 int amount, int radius, int ticks) {
        boolean matches(int index, ResourceLocation host) {
            return index >= 0 && index < steps.size() && steps.get(index).contains(host);
        }
    }

    private static volatile Map<ResourceLocation,List<Route>> index = Map.of();

    static List<Route> at(ResourceLocation host) { return index.getOrDefault(host, List.of()); }

    private static int number(JsonObject root, String key, int min, int max) {
        var value = root.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Missing number " + key);
        int n = value.getAsBigDecimal().intValueExact();
        if (n < min || n > max) throw new IllegalArgumentException("Outside bounds: " + key);
        return n;
    }

    private static Stock stock(JsonObject root, String key) {
        var row = GsonHelper.getAsJsonObject(root, key);
        var id = ResourceLocation.parse(GsonHelper.getAsString(row, "item"));
        var item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        int n = number(row, "count", 1, 64);
        // A route specifies total units. RouteWork divides the bill and output into legal stacks.
        if (item == Items.AIR)
            throw new IllegalArgumentException("Invalid stack " + id);
        return item == null ? null : new Stock(item, n);
    }

    private static Route parse(String id, JsonObject row) {
        var steps = new ArrayList<List<ResourceLocation>>();
        var seen = new HashSet<ResourceLocation>();
        for (var raw : GsonHelper.getAsJsonArray(row, "steps")) {
            var step = new ArrayList<ResourceLocation>();
            for (var choice : raw.getAsJsonArray()) {
                var host = ResourceLocation.parse(choice.getAsString());
                if (!seen.add(host)) throw new IllegalArgumentException("Repeated station " + host);
                step.add(host);
            }
            if (step.isEmpty()) throw new IllegalArgumentException("Empty station");
            steps.add(List.copyOf(step));
        }
        if (steps.size() < 2 || steps.size() > 12) throw new IllegalArgumentException("Expected 2–12 stations");
        var feed = stock(row, "feed");
        var extra = stock(row, "extra");
        var kind = Kind.valueOf(GsonHelper.getAsString(row, "kind"));
        if (row.has("product") != (kind == Kind.PRODUCT) || row.has("effect") != (kind == Kind.AURA))
            throw new IllegalArgumentException("Conflicting result " + id);
        var product = kind == Kind.PRODUCT ? stock(row, "product") : null;
        var effect = kind == Kind.AURA ? ResourceLocation.parse(GsonHelper.getAsString(row, "effect")) : null;
        int amount = switch (kind) {
            case PRODUCT -> 0;
            case REPAIR -> number(row, "durability", 1, 1024);
            case CHARGE -> number(row, "fe", 1, 10000000);
            case AURA, SERVICE -> number(row, "seconds", 1, 3600);
        };
        int radius = kind == Kind.AURA ? number(row, "radius", 1, 96) : 0;
        int ticks = number(row, "ticks", 20, 72000);
        int act = number(row, "act", 0, 10);
        // Core-only profiles may omit an ingredient, product or spell. Never drop a missing cost.
        if (feed == null || extra == null || (kind == Kind.PRODUCT && product == null)
                || (effect != null && !BuiltInRegistries.MOB_EFFECT.containsKey(effect))) return null;
        if (feed.item == extra.item || (product != null && (feed.item == product.item || extra.item == product.item)))
            throw new IllegalArgumentException("Overlapping inputs or output " + id);
        var revision = java.util.UUID.nameUUIDFromBytes(row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return new Route(id, revision, GsonHelper.getAsString(row, "name"), act, List.copyOf(steps),
                feed, extra, kind, product, effect, amount, radius, ticks);
    }

    static Map<ResourceLocation,List<Route>> read(Map<ResourceLocation,JsonElement> files) {
        Map<ResourceLocation,List<Route>> next = new HashMap<>();
        for (var file : new TreeMap<>(files).entrySet()) {
            for (var entry : file.getValue().getAsJsonObject().entrySet()) {
                var id = file.getKey() + "/" + entry.getKey();
                var route = parse(id, entry.getValue().getAsJsonObject());
                if (route == null) {
                    ExileCore.LOGGER.debug("Skipping unavailable production route {}", id);
                    continue;
                }
                for (var step : route.steps) for (var host : step) {
                    var routes = next.computeIfAbsent(host, ignored -> new ArrayList<>());
                    for (var other : routes) if (other.feed.item == route.feed.item)
                        throw new IllegalArgumentException("Ambiguous feed at " + host + ": " + other.id + ", " + id);
                    routes.add(route);
                }
            }
        }
        next.replaceAll((id, rows) -> List.copyOf(rows));
        return Map.copyOf(next);
    }

    @Override protected void apply(Map<ResourceLocation,JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        try {
            index = read(files);
            if (ExileCore.LOGGER.isInfoEnabled()) {
                long count = index.values().stream().flatMap(List::stream).map(Route::id).distinct().count();
                ExileCore.LOGGER.info("Loaded {} production routes across {} stations", count, index.size());
            }
        }
        catch (RuntimeException e) { ExileCore.LOGGER.error("Keeping previous production routes after invalid data", e); }
    }
}
