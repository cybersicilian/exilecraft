package com.cybersicilian.exile_commons.economy;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.RoomVerbs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercise the release rows, including the actual bills exported to the linked economy. */
class ManufacturingTest {
    private final CommodityRegistry goods = new CommodityRegistry();
    private final Map<String, Profession> jobs = new LinkedHashMap<>();
    private final Map<String, JsonObject> orders = new LinkedHashMap<>();
    private final Map<String, String> tags = new LinkedHashMap<>();
    private final List<Appetites.Basket> baskets = new ArrayList<>();
    private final Set<String> needs = new HashSet<>(TownWants.DEFAULT_NEEDS);

    private static JsonObject resource(String path) throws IOException {
        try (var in = ManufacturingTest.class.getResourceAsStream("/data/exile_commons/" + path + ".json")) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @BeforeEach void load() throws IOException {
        for (String name : List.of("appetites", "defaults", "workshops")) {
            var root = resource("exile/economy/" + name);
            if (root.has("appetites")) EconomyRows.appetites(root.getAsJsonObject("appetites"), needs, baskets);
            if (root.has("commodities")) root.getAsJsonObject("commodities").entrySet().forEach(e -> {
                var row = e.getValue().getAsJsonObject();
                goods.add(EconomyRows.commodity(e.getKey(), row));
                tags.put(e.getKey(), row.get("tag").getAsString().split(":")[1]);
            });
            if (root.has("professions")) root.getAsJsonObject("professions").entrySet().forEach(e ->
                    jobs.put(e.getKey(), EconomyRows.profession(e.getKey(), e.getValue().getAsJsonObject())));
            if (root.has("workshops")) root.getAsJsonObject("workshops").entrySet().forEach(e ->
                    orders.put(e.getKey(), e.getValue().getAsJsonObject()));
        }
        goods.workshops(WorkshopCatalog.read(orders, goods, jobs, baskets));
        TownWants.setTable(new Appetites(baskets), needs);
    }

    @AfterEach void restore() {
        TownWants.setTable(Appetites.EMPTY, TownWants.DEFAULT_NEEDS);
    }

    private static Settlement town(Tier tier, String... staff) {
        var s = new Settlement(new UUID(0, 2), "Quay", 20_000);
        s.tier = tier;
        for (String trade : staff) {
            var p = new Townsperson(new UUID(1, s.people.size() + 1L), null);
            p.profession = trade;
            s.people.add(p);
        }
        return s;
    }

    @Test void physicalGoodsHaveDistinctTagsSuppliersAndCustomers() throws IOException {
        var sold = new HashSet<String>();
        var bought = new HashSet<String>();
        for (var trade : jobs.values()) {
            var line = goods.workshops().counter(trade.id());
            sold.addAll(line.sells());
            sold.add(trade.product());
            bought.addAll(line.buys());
            bought.addAll(trade.inputs().keySet());
            assertTrue(java.util.Collections.disjoint(line.sells(), line.buys()), trade.id());
        }
        var missing = new TreeSet<String>();
        var concrete = new HashSet<String>();
        var alternatives = Map.of(
                "paper", List.of("minecraft:paper", "exile_core:parchment"),
                "wax", List.of("minecraft:honeycomb", "complicated_bees:beeswax"));
        var town = town(Tier.CITY, jobs.keySet().toArray(String[]::new));
        for (Commodity c : goods.all()) {
            var values = resource("tags/item/" + tags.get(c.id())).getAsJsonArray("values");
            assertFalse(values.isEmpty(), c.id());
            if (!c.localOrder()) continue;
            var expected = alternatives.get(c.id());
            assertEquals(expected == null ? 1 : expected.size(), values.size(), c.id());
            for (int i = 0; i < values.size(); i++) {
                var entry = values.get(i);
                String item = entry.isJsonPrimitive() ? entry.getAsString() : entry.getAsJsonObject().get("id").getAsString();
                if (expected != null) {
                    assertEquals(expected.get(i), item);
                    if (i == 0) assertTrue(entry.isJsonPrimitive(), item);
                    else assertFalse(entry.getAsJsonObject().get("required").getAsBoolean(), item);
                }
                assertTrue(concrete.add(item), item);
                assertFalse(item.contains("emerald") || item.startsWith("#"), item);
            }
            assertTrue(sold.contains(c.id()), "No supplier for " + c.id());
            assertTrue(town.target(c) > 0, "No demand for " + c.id());
            if (!bought.contains(c.id())) missing.add(c.id());
        }
        for (var items : alternatives.values()) assertTrue(concrete.containsAll(items), items.toString());
        assertTrue(missing.isEmpty(), "No trade buys " + missing);
        assertTrue(goods.workshops().counter("smith").sells().containsAll(Set.of("chain", "iron_sheet", "iron_rods")));
        assertTrue(goods.workshops().line(ShopRoster.Kind.JOINER).containsAll(Set.of("boards", "frames", "hinges", "pegs", "rope", "panes")));
        assertFalse(goods.workshops().line(ShopRoster.Kind.JOINER).contains("tubes"));
        assertTrue(goods.workshops().counter("builder").restocks().containsAll(Set.of("boards", "pegs", "hinges")));
        assertFalse(goods.workshops().counter("scribe").sells().contains("minecarts"));
        assertTrue(goods.workshops().line(ShopRoster.Kind.IRONMONGER).containsAll(Set.of("screws", "nails", "hinges")));
    }

    @Test void allWorkshopInputsHaveAFinitePathFromLabour() {
        var ready = new TreeSet<String>();
        boolean more;
        do {
            int n = ready.size();
            for (var p : jobs.values()) if (ready.containsAll(p.inputs().keySet())) ready.add(p.product());
            for (var b : goods.workshops().batches()) if (ready.containsAll(b.perUnit().keySet())) ready.add(b.product());
            more = ready.size() != n;
        } while (more);
        var missing = new TreeSet<String>();
        for (var b : goods.workshops().batches()) if (!ready.contains(b.product())) missing.add(b.product());
        assertTrue(missing.isEmpty(), missing.toString());
    }

    @Test void aPartlyUsedPieceLeavesRoomForAWholeInputDelivery() {
        for (var batch : goods.workshops().batches()) {
            batch.perUnit().forEach((id, amount) -> {
                Commodity input = goods.require(id);
                if (!input.localOrder()) return;
                var market = new Market(100_000);
                market.setStock(id, 0.25);
                int pieces = (int) Math.ceil(amount * batch.units() - 1e-9);
                var delivery = market.sellToTown(input, pieces, 0, 1, true);
                assertEquals(pieces, delivery.units(), batch.product() + " needs " + id);
                assertEquals(pieces + 0.25, market.stock(id), 1e-6);
                assertTrue(delivery.coins() > 0);
                assertEquals(100_000 - delivery.coins(), market.treasury());
                assertTrue(market.stock(id) <= input.orderSize());
            });
        }
    }

    @Test void aBowlDeliveryRestartsTheRiverKitchenAndTheHutDoublesThroughput() {
        var stew = goods.require("baked_cod_stew");
        assertFalse(stew.canSupply(Tier.HAMLET, 1));
        assertFalse(stew.canSupply(Tier.VILLAGE, 0));
        assertTrue(stew.canSupply(Tier.VILLAGE, 1));
        for (boolean hut : List.of(false, true)) {
            var s = town(Tier.VILLAGE, "cook");
            s.rooms.put(RoomType.KITCHEN, 1);
            if (hut) s.rooms.put(RoomType.FISHERS_HUT, 1);
            for (String id : List.of("fish", "fuel", "produce")) s.market.setStock(id, 10);
            assertFalse(RoomVerbs.work(s, goods, jobs).containsKey(stew.id()));
            assertEquals(10, s.market.stock("fish"));
            s.market.setStock("bowls", 4);
            int pieces = hut ? 4 : 2;
            var exported = EconomyView.roomVerbs(s, goods).getAsJsonArray("make");
            assertTrue(exported.asList().stream().map(e -> e.getAsJsonObject()).anyMatch(row ->
                    stew.id().equals(row.get("good").getAsString()) && row.get("amount").getAsDouble() == pieces));
            assertEquals(4, s.market.stock("bowls"));
            assertEquals(pieces, RoomVerbs.work(s, goods, jobs).get(stew.id()), 1e-6);
            assertEquals(4 - pieces, s.market.stock("bowls"));
            assertEquals(10 - pieces, s.market.stock("fish"));
        }
    }

    @Test void aRoadLetsAnInlandTownEatTheCoastsSurplus() {
        var coast = town(Tier.VILLAGE, "cook");
        var hill = town(Tier.VILLAGE, "miner");
        var a = new TownTrade.Stall(new UUID(1, 1), coast.market, coast::target);
        var b = new TownTrade.Stall(new UUID(1, 2), hill.market, hill::target);
        var road = new Transport.Link(a.id(), b.id(), 300);
        road.built = Transport.Kind.ROAD;
        String stew = "baked_cod_stew";
        coast.market.setStock(stew, 8);
        long before = hill.market.treasury();
        TownTrade.haul(road, a, b, goods, TownTrade.Terms.FREE);
        assertTrue(hill.market.stock(stew) > 0);
        assertTrue(hill.market.treasury() < before);
        assertTrue(coast.market.stock(stew) < 8);
        assertTrue(coast.market.stock(stew) >= coast.target(goods.require(stew)));
        assertTrue(hill.step(goods, jobs, UUID::randomUUID).fedFraction() > 0);
    }

    @Test void oneCookSplitsOrdersAcrossDaysAndHouseholdsEatTheResults() {
        var s = town(Tier.VILLAGE, "cook");
        s.rooms.put(RoomType.KITCHEN, 1);
        for (String id : List.of("fish", "fuel", "produce", "bowls", "bone")) s.market.setStock(id, 10);
        var first = RoomVerbs.work(s, goods, jobs);
        assertEquals(1, first.size());
        s.day++;
        var second = RoomVerbs.work(s, goods, jobs);
        assertEquals(1, second.size());
        assertNotEquals(first.keySet(), second.keySet());
        var home = town(Tier.TOWN, "scribe");
        var menu = List.of("bone_broth", "baked_cod_stew", "cabbage_rolls", "apple_pie_slice");
        for (var id : menu) home.market.setStock(id, 1);
        var day = home.step(goods, jobs, UUID::randomUUID);
        assertEquals(1, day.fedFraction(), 1e-6);
        assertEquals(4, day.foodVariety());
        for (var id : menu) assertTrue(home.market.stock(id) < 0.9);
    }

    @Test void everyTradeCanFillEachOrderWithPaidInputsAndSellFromRealStock() {
        for (var b : goods.workshops().batches()) {
            Commodity c = goods.require(b.product());
            var s = town(c.minTier(), b.trade());
            s.rooms.put(b.room(), 1);
            // Other lines full, no inputs on the bench. Then fund exactly this batch.
            for (var other : goods.workshops().batches()) s.market.setStock(other.product(), 300);
            s.market.setStock(c.id(), 0);
            b.perUnit().keySet().forEach(i -> s.market.setStock(i, 0));
            if (!b.perUnit().isEmpty()) {
                assertFalse(RoomVerbs.work(s, goods, jobs).containsKey(c.id()), c.id());
            }
            b.perUnit().forEach((i, n) -> s.market.setStock(i, b.units() * n + TownWants.reserve(s, goods.require(i))));
            var before = Map.copyOf(s.market.stockView());
            var made = RoomVerbs.work(s, goods, jobs);
            assertEquals(b.units(), made.getOrDefault(c.id(), 0.0), 1e-6, c.id());
            b.perUnit().forEach((i, n) ->
                    assertEquals(n * b.units(), before.get(i) - s.market.stock(i), 1e-6, c.id() + " uses " + i));
            var offer = ShopLots.sells(s.market, c, s.target(c), 64).orElseThrow(() -> new AssertionError(c.id()));
            assertTrue(TradePrices.covers(s.market, c, s.target(c), offer), c.id());
            long coins = s.market.treasury();
            ShopLots.apply(s.market, offer);
            assertEquals(b.units() - offer.units(), s.market.stock(c.id()), 1e-6, c.id());
            assertEquals(coins + offer.copper(), s.market.treasury(), c.id());
        }
    }

    @Test void workshopNeedsTheRoomTradeTierAndInputsAndSharesTheLinkedBill() {
        var s = town(Tier.HAMLET, "armorer");
        s.market.setStock("ingots", 10);
        assertFalse(RoomVerbs.work(s, goods, jobs).containsKey("iron_sheet"));
        s.rooms.put(RoomType.WORKSHOP, 1);
        assertFalse(RoomVerbs.work(s, goods, jobs).containsKey("iron_sheet"));
        s.tier = Tier.VILLAGE;
        s.rooms.put(RoomType.SMITHY, 1);
        var link = EconomyView.roomVerbs(s, goods).getAsJsonArray("make");
        var sheet = link.asList().stream().map(x -> x.getAsJsonObject())
                .filter(x -> x.get("good").getAsString().equals("iron_sheet")).findFirst().orElseThrow();
        assertEquals(1, sheet.get("workers").getAsInt());
        assertEquals(1, sheet.getAsJsonObject("from").get("ingots").getAsDouble());
        assertEquals(4, sheet.get("amount").getAsDouble());
        assertEquals(4, RoomVerbs.work(s, goods, jobs).get("iron_sheet"));
        assertEquals(6, s.market.stock("ingots"));
        s.people.clear();
        assertFalse(RoomVerbs.work(s, goods, jobs).containsKey("iron_sheet"));
    }

    @Test void aWorkerAlreadyMakingRealItemsDoesNotAlsoMakeBookStock() {
        var s = town(Tier.TOWN, "armorer");
        s.rooms.put(RoomType.WORKSHOP, 1);
        s.market.setStock("ingots", 20);
        var old = Settlement.REAL_WORK;
        try {
            Settlement.REAL_WORK = (a, trade) -> a == s && trade.equals("armorer");
            assertTrue(RoomVerbs.work(s, goods, jobs).isEmpty());
            assertFalse(EconomyView.roomVerbs(s, goods).has("make"));
            assertEquals(20, s.market.stock("ingots"));
        } finally {
            Settlement.REAL_WORK = old;
        }
    }

    @Test void quietOrdersShareInputBudgetsAndFiniteLabour() {
        var s = town(Tier.CITY, "smith", "armorer", "smith", "armorer");
        s.rooms.put(RoomType.WORKSHOP, 2);
        s.market.setStock("ingots", 5);
        var make = EconomyView.roomVerbs(s, goods).getAsJsonArray("make");
        double spent = 0;
        for (var row : make) {
            var j = row.getAsJsonObject();
            var from = j.getAsJsonObject("from");
            if (from.has("ingots")) spent += from.get("ingots").getAsDouble()
                    * j.get("amount").getAsDouble() * j.get("workers").getAsInt();
        }
        assertTrue(spent > 0 && spent <= 5, "ingots committed " + spent);
        RoomVerbs.work(s, goods, jobs);
        assertEquals(5 - spent, s.market.stock("ingots"), 1e-6);
    }

    @Test void rejectBadRowsWithoutPartiallyAddingCustomers() {
        int n = baskets.size();
        var bad = orders.get("iron_sheet").deepCopy();
        bad.getAsJsonObject("make").getAsJsonObject("from").addProperty("iron_sheet", 1);
        orders.put("iron_sheet", bad);
        assertThrows(IllegalArgumentException.class, () -> WorkshopCatalog.read(orders, goods, jobs, baskets));
        assertEquals(n, baskets.size());
    }

    @Test void neutralPricesSupportSeveralWaysToEarnFromPurchasedMaterials() {
        for (String id : List.of("iron_rods", "frames", "rails", "rope", "lanterns", "cogs", "pumps", "flutes")) {
            var batch = goods.workshops().batches().stream().filter(b -> b.product().equals(id)).findFirst().orElseThrow();
            var s = town(Tier.CITY, batch.trade());
            long spent = 0;
            for (var e : batch.perUnit().entrySet()) {
                Commodity in = goods.require(e.getKey());
                int n = (int) Math.ceil(batch.units() * e.getValue());
                s.market.setStock(in.id(), n + Math.max(3, s.target(in)));
                var purchase = s.market.buyFromTown(in, n, s.target(in), 1, s.market.treasury());
                assertEquals(n, purchase.units());
                spent += purchase.coins();
            }
            Commodity c = goods.require(id);
            var sale = s.market.sellToTown(c, batch.units(), s.target(c), 1);
            assertEquals(batch.units(), sale.units(), id);
            assertTrue(sale.coins() > spent, id + " cost " + spent + " but earned " + sale.coins());
        }
    }

    @Test void heldOffersAndSplitPaymentsCannotMultiplyAWorkshopShelf() throws IOException {
        var optional = resource("exile/economy/workshops_fittings");
        optional.getAsJsonObject("commodities").entrySet().forEach(e ->
                goods.add(EconomyRows.commodity(e.getKey(), e.getValue().getAsJsonObject())));
        int stale = 0;
        int partial = 0;
        for (var commodity : goods.all()) {
            var sequence = new MarketSequence(commodity);
            sequence.check();
            stale += sequence.staleOffers();
            partial += sequence.partFilled();
        }
        assertTrue(stale > 0 && partial > 0, "Expected held quotes and limited stock to matter");
    }

    @Test void equippedAndBasicLinesSpendTheSameMetalForDifferentYields() {
        for (boolean mill : List.of(false, true)) {
            var s = town(Tier.VILLAGE, "smith");
            for (var b : goods.workshops().batches()) s.market.setStock(b.product(), 200);
            s.rooms.put(RoomType.WORKSHOP, 1);
            if (mill) s.rooms.put(RoomType.byId("factory_floor"), 1);
            s.market.setStock("iron_rods", 0);
            s.market.setStock("ingots", 2);
            int expected = mill ? 4 : 2;
            var exported = EconomyView.roomVerbs(s, goods).getAsJsonArray("make").get(0).getAsJsonObject();
            assertEquals("iron_rods", exported.get("good").getAsString());
            assertEquals(expected, exported.get("amount").getAsDouble());
            assertEquals(2.0 / expected, exported.getAsJsonObject("from").get("ingots").getAsDouble());
            assertEquals(expected, RoomVerbs.work(s, goods, jobs).get("iron_rods"), 1e-6);
            assertEquals(0, s.market.stock("ingots"), 1e-6);
        }
    }

    @Test void oneFloorSharesSeatsAcrossTradesAndRotatesDemand() {
        var s = town(Tier.TOWN, "builder", "smith", "armorer", "toolsmith", "tailor", "mechanic");
        s.rooms.put(RoomType.WORKSHOP, 1);
        var lines = new HashSet<String>();
        for (int d = 0; d < 36; d++) {
            s.day = d;
            for (var c : goods.all()) s.market.setStock(c.id(), 400);
            for (var id : List.of("carpets", "iron_rods", "iron_sheet", "iron_wire", "buckets", "boards",
                    "chests", "paddles", "wheels", "scaffolds", "shafts", "contacts")) s.market.setStock(id, 0);
            var made = RoomVerbs.work(s, goods, jobs);
            assertTrue(made.size() <= Settlement.WORKERS_PER_ROOM, made.toString());
            lines.addAll(made.keySet());
        }
        assertTrue(lines.size() >= 5, lines.toString());
    }

    @Test void anOpeningShipmentCanBecomeFittingsAndThenRestockAfterAPurchase() {
        var s = town(Tier.VILLAGE, "builder", "woodcutter", "fletcher", "farmer", "farmer", "farmer",
                "gardener", "shepherd", "smith", "miner", "armorer", "collier", "fisher", "mason", "tailor", "glassblower");
        s.rooms.put(RoomType.WORKSHOP, 5);
        s.rooms.put(RoomType.FARMHOUSE, 5);
        s.people.forEach(p -> p.founder = true);
        s.market.setStock("grain", 1000);
        // One funded delivery, then no injected joinery supplies for the whole simulation.
        var delivery = s.market.sellToTown(goods.require("timber"), 6, s.target(goods.require("timber")), 1);
        assertTrue(delivery.units() > 0 && delivery.coins() > 0);
        var seen = new HashSet<String>();
        var bought = new HashSet<String>();
        var refilled = new TreeSet<String>();
        for (int day = 1; day <= 84; day++) {
            var forecast = ChainReadout.of(s, goods, jobs);
            var made = s.step(goods, jobs, UUID::randomUUID).produced();
            for (var line : forecast) {
                assertEquals(line.made(), made.getOrDefault(line.good(), 0.0), 1e-6, day + " " + line.good());
            }
            for (String good : List.of("boards", "pegs", "cordage", "frames", "hinges", "iron_sheet", "panes")) {
                if (made.getOrDefault(good, 0.0) > 0) {
                    seen.add(good);
                    if (bought.contains(good)) refilled.add(good);
                }
                var c = goods.require(good);
                if (!bought.contains(good) && s.market.stock(good) >= 1) {
                    var purchase = s.market.buyFromTown(c, 1, s.target(c), 1, 1000);
                    if (purchase.units() > 0) bought.add(good);
                }
            }
            assertTrue(s.market.stockView().values().stream().allMatch(n -> n >= -1e-7 && Double.isFinite(n)));
        }
        assertTrue(refilled.containsAll(Set.of("boards", "pegs", "frames", "hinges", "iron_sheet")),
                "Made " + seen + ", bought " + bought + ", refilled " + refilled);
    }

    @Test void developmentAndTheNearbyActBothGateSalesAndShelves() {
        var c = goods.require("nails");
        assertFalse(c.canSupply(Tier.VILLAGE, 6));
        assertFalse(c.canSupply(Tier.CITY, 2));
        assertTrue(c.canSupply(Tier.TOWN, 3));
        assertTrue(goods.require("pegs").canSupply(Tier.HAMLET, 0));
    }

    @Test void aNewBuilderArrivesWithComponentsWithinTheOrdinaryFourDayEndowment() {
        var s = town(Tier.HAMLET, "builder");
        Profession job = jobs.get("builder");
        long money = s.market.treasury();
        s.bringStockInTrade(s.people.getFirst(), goods, jobs);
        double value = s.market.stockView().entrySet().stream().mapToDouble(e ->
                e.getValue() * goods.require(e.getKey()).baseValue()).sum();
        assertEquals(Math.ceil(job.output() * Settlement.STOCK_IN_TRADE_DAYS)
                * goods.require(job.product()).baseValue(), value, 1e-6);
        assertEquals(money, s.market.treasury());
        for (String good : List.of("boards", "pegs", "frames", "hinges")) assertTrue(s.market.stock(good) >= 1, good);
        assertTrue(s.market.stock(job.product()) >= 1);
    }

    @Test void optionalLineNeedsEveryPartBeforeReplacingTheContactBill() throws IOException {
        var optional = resource("exile/economy/workshops_fittings");
        assertFalse(EconomyRows.enabled(optional, i -> !i.equals("exile_core:brass_foil")));
        assertTrue(EconomyRows.enabled(optional, i -> true));
        var bill = orders.get("redstone_contacts").getAsJsonObject("make").getAsJsonObject("from");
        assertFalse(bill.has("copper_springs"));
        optional.getAsJsonObject("commodities").entrySet().forEach(e ->
                goods.add(EconomyRows.commodity(e.getKey(), e.getValue().getAsJsonObject())));
        optional.getAsJsonObject("workshops").entrySet().forEach(e -> orders.put(e.getKey(), e.getValue().getAsJsonObject()));
        var extended = WorkshopCatalog.read(orders, goods, jobs, new ArrayList<>());
        assertTrue(extended.batches().stream().anyMatch(b -> b.product().equals("copper_springs")));
        assertTrue(orders.get("redstone_contacts").getAsJsonObject("make").getAsJsonObject("from").has("copper_springs"));
    }
}
