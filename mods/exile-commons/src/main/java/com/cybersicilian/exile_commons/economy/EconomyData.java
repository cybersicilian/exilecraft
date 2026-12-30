package com.cybersicilian.exile_commons.economy;

import static com.cybersicilian.exile_commons.economy.EconomyRows.num;
import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import com.cybersicilian.exile_core.shop.ShopValues;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Datapack tables in data/<namespace>/exile/economy/*.json. Later files replace rows by id. */
public final class EconomyData extends SimpleJsonResourceReloadListener {
    public static final EconomyData INSTANCE = new EconomyData();
    private static Map<String, TagKey<Item>> tags = Map.of();
    private static PriceLevel.Params inflation = PriceLevel.Params.DEFAULTS;

    public static PriceLevel.Params inflation() { return inflation; }

    private EconomyData() { super(new Gson(), "exile/economy"); }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        CommodityRegistry goods = new CommodityRegistry();
        Map<String, Profession> jobs = new LinkedHashMap<>();
        Map<String, JsonObject> workshops = new LinkedHashMap<>();
        Map<String, TagKey<Item>> itemTags = new LinkedHashMap<>();
        PriceLevel.Params[] money = {PriceLevel.Params.DEFAULTS};
        Set<String> needs = new TreeSet<>(TownWants.DEFAULT_NEEDS);
        List<Appetites.Basket> baskets = new ArrayList<>();
        for (var file : files.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            try {
                JsonObject root = file.getValue().getAsJsonObject();
                if (!EconomyRows.enabled(root, id -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id)))) continue;
                if (root.has("commodities")) for (var entry : root.getAsJsonObject("commodities").entrySet()) {
                    JsonObject row = entry.getValue().getAsJsonObject();
                    String id = entry.getKey();
                    Commodity c = EconomyRows.commodity(id, row);
                    TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(row.get("tag").getAsString()));
                    goods.add(c);
                    itemTags.put(id, tag);
                }
                if (root.has("workshops")) root.getAsJsonObject("workshops").entrySet()
                        .forEach(e -> workshops.put(e.getKey(), e.getValue().getAsJsonObject()));
                if (root.has("inflation")) money[0] = inflation(root.getAsJsonObject("inflation"), money[0]);
                if (root.has("appetites")) EconomyRows.appetites(root.getAsJsonObject("appetites"), needs, baskets);
                if (root.has("professions")) for (var entry : root.getAsJsonObject("professions").entrySet()) {
                    JsonObject row = entry.getValue().getAsJsonObject();
                    jobs.put(entry.getKey(), EconomyRows.profession(entry.getKey(), row));
                }
            } catch (RuntimeException ex) {
                ExileCommons.LOG.error("Invalid economy file {}, keeping the previous market", file.getKey(), ex);
                return;
            }
        }
        jobs.entrySet().removeIf(e -> {
            Profession p = e.getValue();
            boolean invalid = goods.get(p.product()).isEmpty() || p.inputs().keySet().stream().anyMatch(id -> goods.get(id).isEmpty())
                    || (p.offSeason() != null && goods.get(p.offSeason()).isEmpty());
            if (invalid) ExileCommons.LOG.error("Profession {} references unknown commodities", e.getKey());
            return invalid;
        });
        baskets.removeIf(b -> {
            boolean unknown = b.adds().portions().keySet().stream().anyMatch(id -> goods.get(id).isEmpty());
            if (unknown) ExileCommons.LOG.error("Appetite basket {} names unknown commodities", b.trait());
            return unknown;
        });
        try {
            goods.workshops(WorkshopCatalog.read(workshops, goods, jobs, baskets));
        } catch (RuntimeException ex) {
            ExileCommons.LOG.error("Invalid workshop catalogue, keeping the previous market", ex);
            return;
        }
        TownWants.setTable(new Appetites(baskets), needs);
        DailyTick.goods = goods;
        DailyTick.professions = Map.copyOf(jobs);
        // Chests and conveyors ask on every scan. Preserve tag precedence without sorting on the hot path.
        tags = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(itemTags));
        inflation = money[0];
    }

    private static PriceLevel.Params inflation(JsonObject o, PriceLevel.Params d) {
        return new PriceLevel.Params(num(o, "elasticity", d.elasticity()), num(o, "min", d.min()), num(o, "max", d.max()),
                num(o, "drift", d.drift()), num(o, "hold_days", d.holdDays()),
                o.has("player_reserve") ? o.get("player_reserve").getAsLong() : d.playerReserve(),
                num(o, "reserve_exponent", d.reserveExponent()),
                o.has("active_days") ? o.get("active_days").getAsInt() : d.activeDays(),
                o.has("reserve_steps") ? o.get("reserve_steps").getAsInt() : d.reserveSteps(),
                o.has("level_cap") ? o.get("level_cap").getAsInt() : d.levelCap());
    }

    /** The item tag that holds a commodity's goods. */
    public static Optional<TagKey<Item>> tag(String commodity) {
        return Optional.ofNullable(tags.get(commodity));
    }

    /** Emeralds are never a good: no trade, shop or price takes or gives them (progression README rule 8). */
    private static final TagKey<Item> EMERALDS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "gems/emerald"));

    public static Optional<Commodity> commodityFor(ItemStack stack) {
        if (stack.isEmpty() || ShopValues.holdsContents(stack) || stack.is(EMERALDS) || stack.is(Items.EMERALD)) {
            return Optional.empty();
        }
        // A cured cut is the same item as the raw one, marked: it counts as the town's stores, not its meat (#2363)
        if (stack.has(com.cybersicilian.exile_core.food.ExileFood.CURED.get())) {
            Optional<Commodity> stores = DailyTick.goods.get(com.cybersicilian.exile_commons.town.Settlement.STORES);
            if (stores.isPresent()) {
                return stores;
            }
        }
        return tags.entrySet().stream()
                .filter(e -> stack.is(e.getValue())).map(e -> DailyTick.goods.get(e.getKey()).orElse(null))
                .filter(java.util.Objects::nonNull).findFirst();
    }
}
