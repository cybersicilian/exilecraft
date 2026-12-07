package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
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
        Map<String, TagKey<Item>> itemTags = new LinkedHashMap<>();
        PriceLevel.Params[] money = {PriceLevel.Params.DEFAULTS};
        Set<String> needs = new TreeSet<>(TownWants.DEFAULT_NEEDS);
        List<Appetites.Basket> baskets = new ArrayList<>();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(file -> {
            try {
                JsonObject root = file.getValue().getAsJsonObject();
                if (root.has("commodities")) for (var entry : root.getAsJsonObject("commodities").entrySet()) {
                    JsonObject row = entry.getValue().getAsJsonObject();
                    String id = entry.getKey();
                    List<Double> yields = new ArrayList<>();
                    if (row.has("season_yield")) row.getAsJsonArray("season_yield").forEach(v -> yields.add(v.getAsDouble()));
                    Commodity c = new Commodity(id, row.get("base_value").getAsLong(), row.get("daily_use").getAsDouble(),
                            row.get("food").getAsBoolean(), Tier.valueOf(row.get("min_tier").getAsString().toUpperCase(Locale.ROOT)),
                            row.has("kind") ? CommodityKind.valueOf(row.get("kind").getAsString().toUpperCase(Locale.ROOT))
                                    : CommodityKind.STAPLE, num(row, "spoil", 0), yields);
                    TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(row.get("tag").getAsString()));
                    if (c.dailyUse() < 0 || !Double.isFinite(c.dailyUse())) throw new IllegalArgumentException("invalid daily_use " + id);
                    goods.add(c);
                    itemTags.put(id, tag);
                }
                if (root.has("inflation")) money[0] = inflation(root.getAsJsonObject("inflation"), money[0]);
                if (root.has("appetites")) appetites(root.getAsJsonObject("appetites"), needs, baskets);
                if (root.has("professions")) for (var entry : root.getAsJsonObject("professions").entrySet()) {
                    JsonObject row = entry.getValue().getAsJsonObject();
                    RoomType room = RoomType.byId(row.get("work_room").getAsString());
                    if (room == null || room == RoomType.UNKNOWN) throw new IllegalArgumentException("invalid room " + entry.getKey());
                    Map<String, Double> inputs = new LinkedHashMap<>();
                    row.getAsJsonObject("inputs").entrySet().forEach(e -> inputs.put(e.getKey(), e.getValue().getAsDouble()));
                    double output = row.get("output").getAsDouble();
                    if (!Double.isFinite(output) || output <= 0 || inputs.values().stream().anyMatch(v -> !Double.isFinite(v) || v < 0))
                        throw new IllegalArgumentException("invalid output or inputs " + entry.getKey());
                    jobs.put(entry.getKey(), new Profession(entry.getKey(), room, row.get("product").getAsString(), output,
                            Map.copyOf(inputs), row.get("skill").getAsString(),
                            row.has("off_season") ? row.get("off_season").getAsString() : null,
                            row.has("surplus") && row.get("surplus").getAsBoolean()));
                }
            } catch (RuntimeException ex) {
                ExileCommons.LOG.error("Invalid economy file {}: {}", file.getKey(), ex.getMessage());
            }
        });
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
        TownWants.setTable(new Appetites(baskets), needs);
        DailyTick.goods = goods;
        DailyTick.professions = Map.copyOf(jobs);
        tags = Map.copyOf(itemTags);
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

    /**
     * An {@code appetites} block (docs/economy.md § Appetites): {@code needs}, goods whose daily use counts as a need
     * for everyone, and {@code baskets}, trait to goods ({@code {"fuel": {"need": 0.2}}}) and an optional {@code scale}.
     */
    static void appetites(JsonObject o, Set<String> needs,
                          List<Appetites.Basket> out) {
        if (o.has("needs")) o.getAsJsonArray("needs").forEach(e -> needs.add(e.getAsString()));
        if (!o.has("baskets")) return;
        for (var basket : o.getAsJsonObject("baskets").entrySet()) {
            JsonObject row = basket.getValue().getAsJsonObject();
            double scale = num(row, "scale", 1);
            Map<String, Appetite.Portion> goods = new LinkedHashMap<>();
            for (var good : row.entrySet()) {
                if (good.getKey().equals("scale")) continue;
                JsonObject p = good.getValue().getAsJsonObject();
                boolean need = p.has("need");
                double perDay = p.get(need ? "need" : "want").getAsDouble();
                goods.put(good.getKey(), new Appetite.Portion(perDay, need
                        ? Appetite.Kind.NEED
                        : Appetite.Kind.WANT));
            }
            out.add(new Appetites.Basket(basket.getKey(),
                    new Appetite(goods), scale));
        }
    }

    private static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? o.get(key).getAsDouble() : fallback;
    }

    /** The item tag that holds a commodity's goods. */
    public static Optional<TagKey<Item>> tag(String commodity) {
        return Optional.ofNullable(tags.get(commodity));
    }

    /** Emeralds are never a good: no trade, shop or price takes or gives them (progression README rule 8). */
    private static final TagKey<Item> EMERALDS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "gems/emerald"));

    public static Optional<Commodity> commodityFor(ItemStack stack) {
        if (stack.is(EMERALDS) || stack.is(Items.EMERALD)) {
            return Optional.empty();
        }
        // A cured cut is the same item as the raw one, marked: it counts as the town's stores, not its meat (#2363)
        if (stack.has(com.cybersicilian.exile_core.food.ExileFood.CURED.get())) {
            Optional<Commodity> stores = DailyTick.goods.get(com.cybersicilian.exile_commons.town.Settlement.STORES);
            if (stores.isPresent()) {
                return stores;
            }
        }
        return tags.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .filter(e -> stack.is(e.getValue())).map(e -> DailyTick.goods.get(e.getKey()).orElse(null))
                .filter(java.util.Objects::nonNull).findFirst();
    }
}
