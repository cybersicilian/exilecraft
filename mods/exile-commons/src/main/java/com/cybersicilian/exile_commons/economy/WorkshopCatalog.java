package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Additional batches worked by existing trades. A catalogue belongs to one reload of the market. */
public final class WorkshopCatalog {
    public record Batch(String trade, RoomType room, RoomType improved, String product, int units,
                        Map<String, Double> perUnit, int improvedUnits) {
        /** A powered line either runs two ordinary batches or gets more pieces from one bill. */
        public int capacity(boolean equipped) {
            return equipped ? (improvedUnits > 0 ? improvedUnits : 2 * units) : units;
        }

        public Map<String, Double> cost(boolean equipped) {
            if (!equipped || improvedUnits == 0) return perUnit;
            var scaled = new TreeMap<String, Double>();
            perUnit.forEach((id, n) -> scaled.put(id, n * units / improvedUnits));
            return Map.copyOf(scaled);
        }
    }
    public record Counter(Set<String> sells, Set<String> buys, Set<String> restocks) {
        private static final Counter EMPTY = new Counter(Set.of(), Set.of(), Set.of());
    }

    private final List<Batch> batches = new ArrayList<>();
    private final Map<String, Map<String, Integer>> opening = new LinkedHashMap<>();
    private final Set<String> materials = new LinkedHashSet<>();
    private final Map<String, Counter> counters = new LinkedHashMap<>();
    private final Map<ShopRoster.Kind, Set<String>> outlets = new LinkedHashMap<>();

    public List<Batch> batches() { return java.util.Collections.unmodifiableList(batches); }

    public boolean uses(String good) { return materials.contains(good); }

    public Counter counter(String trade) { return counters.getOrDefault(trade, Counter.EMPTY); }

    public Set<String> line(ShopRoster.Kind kind) {
        var line = outlets.get(kind);
        return line != null ? line : Set.copyOf(kind.goods);
    }

    /** Exchange at most half an arriving trader's normal inventory for a few ready-to-sell supplies.
     * Use the original value of that stock. No visit, restock, promotion or day tick calls this method. */
    public void arrive(Market market, CommodityRegistry goods, Profession job, double units) {
        long price = goods.require(job.product()).baseValue();
        double balance = units * price;
        for (var entry : opening.getOrDefault(job.id(), Map.of()).entrySet()) {
            long cost = goods.require(entry.getKey()).baseValue();
            int n = (int) Math.min(entry.getValue(), Math.floor((balance - units * price / 2) / cost));
            if (n < 1) continue;
            market.addStock(entry.getKey(), n);
            balance -= n * cost;
        }
        market.addStock(job.product(), balance / price);
    }

    private Counter merchant(String trade) {
        return counters.computeIfAbsent(trade, ignored -> new Counter(new LinkedHashSet<>(), new LinkedHashSet<>(), Set.of()));
    }

    /** Inputs are amounts for the whole batch. Room work and the linked economy take amounts per piece. */
    public static WorkshopCatalog read(Map<String, JsonObject> rows, CommodityRegistry goods,
                                       Map<String, Profession> jobs, List<Appetites.Basket> appetites) {
        WorkshopCatalog catalog = new WorkshopCatalog();
        List<Appetites.Basket> wants = new ArrayList<>();
        for (var entry : new TreeMap<>(rows).entrySet()) {
            String good = entry.getKey();
            JsonObject row = entry.getValue();
            Commodity c = goods.require(good);
            if (row.has("make")) {
                JsonObject recipe = row.getAsJsonObject("make");
                String trade = job(recipe.get("trade").getAsString(), jobs);
                var room = recipe.has("room") ? room(recipe, "room") : jobs.get(trade).workRoom();
                var improved = recipe.has("improved") ? room(recipe, "improved") : null;
                int units = recipe.get("units").getAsBigDecimal().intValueExact();
                if (units <= 0 || units > 64 || !c.localOrder()) throw new IllegalArgumentException("bad batch " + good);
                Map<String, Double> inputs = new TreeMap<>();
                for (var ingredient : recipe.getAsJsonObject("from").entrySet()) {
                    String id = ingredient.getKey();
                    double amount = ingredient.getValue().getAsDouble();
                    if (id.equals(good) || !Double.isFinite(amount) || amount <= 0
                            || goods.require(id).minTier().compareTo(c.minTier()) > 0)
                        throw new IllegalArgumentException("bad input " + good + " <- " + id);
                    if (goods.require(id).minAct() > c.minAct())
                        throw new IllegalArgumentException("input opens later than " + good + ": " + id);
                    inputs.put(id, amount / units);
                    catalog.materials.add(id);
                    catalog.merchant(trade).buys.add(id);
                }
                boolean gather = recipe.has("gather") && recipe.get("gather").getAsBoolean();
                if (inputs.isEmpty() != gather) throw new IllegalArgumentException("bad gathering inputs " + good);
                int efficient = recipe.has("improved_units")
                        ? recipe.get("improved_units").getAsBigDecimal().intValueExact() : 0;
                if (efficient != 0 && (efficient <= units || efficient > 64 || improved == null))
                    throw new IllegalArgumentException("bad improved yield " + good);
                catalog.batches.add(new Batch(trade, room, improved, good, units, Map.copyOf(inputs), efficient));
                catalog.merchant(trade).sells.add(good);
            }
            if (row.has("sellers")) for (var seller : row.getAsJsonArray("sellers"))
                catalog.merchant(job(seller.getAsString(), jobs)).sells.add(good);
            if (row.has("opening")) for (var entryStock : row.getAsJsonObject("opening").entrySet()) {
                String trade = job(entryStock.getKey(), jobs);
                int n = entryStock.getValue().getAsBigDecimal().intValueExact();
                if (n < 1 || n > c.orderSize() || !catalog.merchant(trade).sells.contains(good))
                    throw new IllegalArgumentException("invalid opening inventory for " + trade + ": " + good);
                catalog.opening.computeIfAbsent(trade, t -> new LinkedHashMap<>()).put(good, n);
            }
            if (row.has("outlets")) for (var name : row.getAsJsonArray("outlets")) {
                var kind = ShopRoster.Kind.valueOf(name.getAsString().toUpperCase(Locale.ROOT));
                catalog.outlets.computeIfAbsent(kind, k -> new LinkedHashSet<>()).add(good);
            }
            if (row.has("buyers")) for (var buyer : row.getAsJsonObject("buyers").entrySet()) {
                String trade = job(buyer.getKey(), jobs);
                double daily = buyer.getValue().getAsDouble();
                if (!(daily > 0 && Double.isFinite(daily))) throw new IllegalArgumentException("bad demand " + good);
                catalog.merchant(trade).buys.add(good);
                var want = new Appetite.Portion(daily, Appetite.Kind.WANT);
                wants.add(new Appetites.Basket("trade:" + trade, new Appetite(Map.of(good, want))));
            }
        }
        for (Profession job : jobs.values()) {
            catalog.materials.addAll(job.inputs().keySet());
        }
        for (var kind : ShopRoster.Kind.values()) {
            var line = new LinkedHashSet<>(kind.goods);
            line.addAll(catalog.line(kind));
            catalog.outlets.put(kind, line);
        }
        catalog.counters.replaceAll((trade, counter) -> {
            var sells = new LinkedHashSet<>(counter.sells);
            var buys = new LinkedHashSet<>(counter.buys);
            // A craftsperson can sell a part they also use. Switch to a bid when the shelf
            // runs out, without quoting two prices or duplicating the native profession listing.
            sells.remove(jobs.get(trade).product());
            var restocks = new LinkedHashSet<>(buys);
            restocks.addAll(jobs.get(trade).inputs().keySet());
            restocks.retainAll(sells);
            buys.removeAll(sells);
            buys.removeAll(jobs.get(trade).inputs().keySet());
            buys.remove(jobs.get(trade).product());
            return new Counter(java.util.Collections.unmodifiableSet(sells),
                    java.util.Collections.unmodifiableSet(buys), Set.copyOf(restocks));
        });
        catalog.outlets.replaceAll((kind, line) -> java.util.Collections.unmodifiableSet(line));
        appetites.addAll(wants);
        return catalog;
    }

    private static RoomType room(JsonObject row, String field) {
        var room = RoomType.byId(row.get(field).getAsString());
        if (room == null || room == RoomType.UNKNOWN) throw new IllegalArgumentException("unknown room " + row.get(field));
        return room;
    }

    private static String job(String name, Map<String, Profession> jobs) {
        if (!jobs.containsKey(name)) throw new IllegalArgumentException("unknown workshop trade " + name);
        return name;
    }
}
