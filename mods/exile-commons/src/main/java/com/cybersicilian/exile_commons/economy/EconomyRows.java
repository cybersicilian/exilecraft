package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The datapack rows shared by a reload and the settlement simulations without a running server. */
final class EconomyRows {
    private EconomyRows() {}

    /** Gate a whole optional supply chain. Never load a product without its producer or the converse. */
    static boolean enabled(JsonObject root, java.util.function.Predicate<String> present) {
        if (root.has("requires_items"))
            for (var item : root.getAsJsonArray("requires_items"))
                if (!present.test(item.getAsString())) return false;
        return true;
    }

    static Commodity commodity(String id, JsonObject row) {
        List<Double> yields = new ArrayList<>();
        if (row.has("season_yield")) row.getAsJsonArray("season_yield").forEach(v -> yields.add(v.getAsDouble()));
        Commodity c = new Commodity(id, row.get("base_value").getAsLong(), row.get("daily_use").getAsDouble(),
                row.get("food").getAsBoolean(), Tier.valueOf(row.get("min_tier").getAsString().toUpperCase(Locale.ROOT)),
                row.has("kind") ? CommodityKind.valueOf(row.get("kind").getAsString().toUpperCase(Locale.ROOT))
                        : CommodityKind.STAPLE, num(row, "spoil", 0), yields,
                row.has("order_size") ? row.get("order_size").getAsBigDecimal().intValueExact() : 0,
                row.has("min_act") ? row.get("min_act").getAsBigDecimal().intValueExact() : 0);
        if (c.dailyUse() < 0 || !Double.isFinite(c.dailyUse())) throw new IllegalArgumentException("invalid daily_use " + id);
        return c;
    }

    static Profession profession(String id, JsonObject row) {
        RoomType room = RoomType.byId(row.get("work_room").getAsString());
        if (room == null || room == RoomType.UNKNOWN) throw new IllegalArgumentException("invalid room " + id);
        Map<String, Double> inputs = new LinkedHashMap<>();
        row.getAsJsonObject("inputs").entrySet().forEach(e -> inputs.put(e.getKey(), e.getValue().getAsDouble()));
        double output = row.get("output").getAsDouble();
        if (!Double.isFinite(output) || output <= 0 || inputs.values().stream().anyMatch(v -> !Double.isFinite(v) || v < 0))
            throw new IllegalArgumentException("invalid output or inputs " + id);
        return new Profession(id, room, row.get("product").getAsString(), output,
                Map.copyOf(inputs), row.get("skill").getAsString(),
                row.has("off_season") ? row.get("off_season").getAsString() : null,
                row.has("surplus") && row.get("surplus").getAsBoolean());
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

    static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? o.get(key).getAsDouble() : fallback;
    }
}
