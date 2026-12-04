package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * A loaded town kept in step with the economy's database, which runs it (docs/economy.md § What runs where): what
 * the game's players changed here goes up as deltas, and the database's stores, treasury and purses come back down.
 * Each town remembers the figures it last took from the database (its base); whatever differs from that now is the
 * players' doing. Pure: no Minecraft types.
 */
final class EconomySync {
    private EconomySync() {
    }

    /** A town's stores, treasury and purses. */
    record Figures(Map<String, Double> stock, long treasury, Map<UUID, Long> purses) {
        static Figures of(Settlement s) {
            Map<UUID, Long> purses = new HashMap<>();
            for (Townsperson p : s.people) purses.put(p.id, p.purse);
            return new Figures(Map.copyOf(s.market.stockView()), s.market.treasury(), purses);
        }
    }

    /** What changed in each town since its base, as `econ_sync` reads it; towns with no base or no change are left out. */
    static JsonObject deltas(Map<UUID, Figures> now, Map<UUID, Figures> base) {
        JsonObject out = new JsonObject();
        now.forEach((town, n) -> {
            Figures b = base.get(town);
            if (b == null) return;
            JsonObject d = new JsonObject(), stock = new JsonObject(), purses = new JsonObject();
            n.stock().forEach((good, units) -> {
                double change = units - b.stock().getOrDefault(good, 0.0);
                if (Math.abs(change) > 1e-6) stock.addProperty(good, change);
            });
            n.purses().forEach((who, purse) -> {
                long change = purse - b.purses().getOrDefault(who, purse);
                if (change != 0) purses.addProperty(who.toString(), change);
            });
            long treasury = n.treasury() - b.treasury();
            if (stock.isEmpty() && purses.isEmpty() && treasury == 0) return;
            d.add("stock", stock);
            d.add("purses", purses);
            d.addProperty("treasury", treasury);
            out.add(town.toString(), d);
        });
        return out;
    }

    /** The database's figures for each town, from its `econ_town`, `econ_market` and `econ_person` rows. */
    static Map<UUID, Figures> read(List<Map<String, Object>> towns, List<Map<String, Object>> markets,
                                   List<Map<String, Object>> people) {
        Map<UUID, Long> treasury = new HashMap<>();
        Map<UUID, Map<String, Double>> stock = new HashMap<>();
        Map<UUID, Map<UUID, Long>> purses = new HashMap<>();
        for (Map<String, Object> t : towns) treasury.put(id(t.get("town")), num(t.get("treasury")).longValue());
        for (Map<String, Object> m : markets) {
            stock.computeIfAbsent(id(m.get("town")), k -> new TreeMap<>())
                    .put((String) m.get("good"), num(m.get("stock")).doubleValue());
        }
        for (Map<String, Object> p : people) {
            purses.computeIfAbsent(id(p.get("town")), k -> new HashMap<>())
                    .put(id(p.get("person")), num(p.get("purse")).longValue());
        }
        Map<UUID, Figures> out = new HashMap<>();
        treasury.forEach((town, coin) -> out.put(town,
                new Figures(stock.getOrDefault(town, Map.of()), coin, purses.getOrDefault(town, Map.of()))));
        return out;
    }

    /**
     * Sets a town to the database's figures, keeping what changed here while they were on their way ({@code now} against
     * {@code captured}, the figures the deltas were taken from): that goes up with the next deltas.
     */
    static void apply(Settlement s, Figures sim, Figures captured) {
        sim.stock().forEach((good, units) -> {
            double local = s.market.stock(good) - captured.stock().getOrDefault(good, s.market.stock(good));
            s.market.setStock(good, Math.max(0, units + local));
        });
        long local = s.market.treasury() - captured.treasury();
        s.market.addTreasury(sim.treasury() + local - s.market.treasury());
        for (Townsperson p : s.people) {
            Long purse = sim.purses().get(p.id);
            if (purse == null) continue;
            long mine = p.purse - captured.purses().getOrDefault(p.id, p.purse);
            p.purse = Math.max(0, purse + mine);
        }
    }

    private static UUID id(Object o) {
        return UUID.fromString(String.valueOf(o));
    }

    private static Number num(Object o) {
        return o instanceof Number n ? n : Double.parseDouble(String.valueOf(o));
    }
}
