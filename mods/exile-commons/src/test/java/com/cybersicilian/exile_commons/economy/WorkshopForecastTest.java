package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_commons.room.RoomType;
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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopForecastTest {
    private final Settlement town = new Settlement(new UUID(0, 2), "Quay", 20_000);
    private final CommodityRegistry goods = new CommodityRegistry();
    private final Map<String, Profession> jobs = new HashMap<>();
    private final Townsperson worker = new Townsperson(new UUID(0, 1), null);

    @BeforeEach void market() throws IOException {
        var orders = new HashMap<String, JsonObject>();
        for (String name : new String[] {"defaults", "workshops", "workshops_fittings"}) {
            String path = "/data/exile_commons/exile/economy/" + name + ".json";
            try (var in = getClass().getResourceAsStream(path)) {
                assertNotNull(in, path);
                var root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if (root.has("commodities")) root.getAsJsonObject("commodities").entrySet().forEach(e ->
                        goods.add(EconomyRows.commodity(e.getKey(), e.getValue().getAsJsonObject())));
                if (root.has("professions")) root.getAsJsonObject("professions").entrySet().forEach(e ->
                        jobs.put(e.getKey(), EconomyRows.profession(e.getKey(), e.getValue().getAsJsonObject())));
                if (root.has("workshops")) root.getAsJsonObject("workshops").entrySet().forEach(e ->
                        orders.put(e.getKey(), e.getValue().getAsJsonObject()));
            }
        }
        goods.workshops(WorkshopCatalog.read(orders, goods, jobs, new ArrayList<>()));
        town.tier = Tier.VILLAGE;
        worker.profession = "armorer";
    }

    private ChainReadout.Row row(String good) {
        return ChainReadout.of(town, goods, jobs).stream().filter(r -> r.good().equals(good)).findFirst().orElseThrow();
    }

    @Test void diagnoseTheRealBatchThenRunItWithoutSpendingFromThePreview() {
        assertEquals(SupplyCause.ROOM, row("iron_sheet").cause());
        assertEquals("workshop", row("iron_sheet").subject());
        town.rooms.put(RoomType.WORKSHOP, 1);
        assertEquals(SupplyCause.STAFF, row("iron_sheet").cause());
        town.jobs.close("armorer", true);
        assertEquals(SupplyCause.CLOSED, row("iron_sheet").cause());
        town.jobs.close("armorer", false);
        town.people.add(worker);
        assertEquals(SupplyCause.INPUT, row("iron_sheet").cause());
        assertEquals("ingots", row("iron_sheet").focus());
        assertTrue(row("ingots").supply() > 0);
        town.rooms.put(RoomType.SMITHY, 1);
        town.market.setStock("ingots", 10);
        var predicted = row("iron_sheet");
        assertEquals(1, predicted.makers());
        assertEquals(4, predicted.made());
        assertEquals(predicted, row("iron_sheet"));
        assertTrue(worker.skillXp.isEmpty());
        assertEquals(10, town.market.stock("ingots"));
        assertEquals(0, town.market.stock("iron_sheet"));
        assertEquals(predicted.made(), RoomVerbs.work(town, goods, jobs).get("iron_sheet"), 1e-6);
        assertEquals(6, town.market.stock("ingots"));
    }

    @Test void aPartialBatchPaysItsMakerOnlyAndExpiresAtDawn() {
        town.rooms.put(RoomType.WORKSHOP, 1);
        var other = new Townsperson(new UUID(0, 3), null);
        worker.profession = other.profession = "toolsmith";
        town.people.add(worker);
        town.people.add(other);
        town.market.setStock("meals", 10);
        town.market.setStock("ingots", .1);

        assertTrue(row("tools").made() > 0);
        assertEquals(0, TownWants.payWages(town, goods, jobs));
        var day = town.step(goods, jobs, UUID::randomUUID);
        assertEquals(.2, day.produced().get("tools"), 1e-6);
        assertTrue(town.workedToday(worker.id));
        assertFalse(town.workedToday(other.id));
        assertTrue(TownWants.wage(town, worker) > 0);
        assertEquals(0, TownWants.wage(town, other));

        town.step(goods, jobs, UUID::randomUUID);
        assertFalse(town.workedToday(worker.id));
        assertEquals(0, TownWants.wage(town, worker));
        town.market.setStock("ingots", 10);
        town.rooms.clear();
        town.step(goods, jobs, UUID::randomUUID);
        assertEquals(0, TownWants.wage(town, worker));
        town.rooms.put(RoomType.WORKSHOP, 1);
        town.step(goods, jobs, UUID::randomUUID);
        assertTrue(TownWants.wage(town, worker) > 0);
        assertTrue(TownWants.wage(town, other) > 0);
    }

    @Test void physicalWorkKeepsItsWageAndAStationHireStaysOnPayroll() {
        worker.profession = "toolsmith";
        town.people.add(worker);
        var old = Settlement.REAL_WORK;
        try {
            Settlement.REAL_WORK = (s, trade) -> s == town && trade.equals("toolsmith");
            long expected = Math.round(town.pay(worker, jobs.get("toolsmith"), goods) * TownWants.WAGE_SHARE);
            assertTrue(expected > 0);
            assertEquals(expected, TownWants.payWages(town, goods, jobs));
            town.hire(worker, 1, "minecraft:overworld", new UUID(0, 3), town.day);
            assertEquals(0, TownWants.payWages(town, goods, jobs));
        } finally {
            Settlement.REAL_WORK = old;
        }
    }

    @Test void workingAtAStationIsDifferentFromAnEmptyPost() {
        town.rooms.put(RoomType.WORKSHOP, 1);
        town.people.add(worker);
        var old = Settlement.REAL_WORK;
        try {
            Settlement.REAL_WORK = (s, trade) -> s == town && trade.equals("armorer");
            assertEquals(SupplyCause.PHYSICAL, row("iron_sheet").cause());
            assertEquals(0, row("iron_sheet").made());
        } finally {
            Settlement.REAL_WORK = old;
        }
    }

    @Test void oneHandHasOneBatchEvenWhenTwoLinesAreReady() {
        town.tier = Tier.CITY;
        town.rooms.put(RoomType.WORKSHOP, 1);
        worker.profession = "smith";
        town.people.add(worker);
        var lines = goods.workshops().batches().stream().filter(b -> b.trade().equals("smith")
                && b.room() == RoomType.WORKSHOP).toList();
        assertTrue(lines.size() >= 2);
        for (var b : lines) b.perUnit().keySet().forEach(id -> town.market.setStock(id, 100));
        long today = town.day;
        var forecast = ChainReadout.of(town, goods, jobs);
        assertTrue(forecast.stream().anyMatch(r -> r.cause() == SupplyCause.BUSY && "smith".equals(r.subject())));
        assertTrue(forecast.size() > 128);

        // A second look must leave the same order first in line for the coming shift.
        assertEquals(forecast, ChainReadout.of(town, goods, jobs));
        assertEquals(today, town.day);
        var produced = town.step(goods, jobs, UUID::randomUUID).produced();
        int running = 0;
        for (var line : lines) {
            String id = line.product();
            var expected = forecast.stream().filter(r -> r.good().equals(id)).findFirst().orElseThrow();
            if (expected.makers() > 0) running++;
            assertEquals(expected.made(), produced.getOrDefault(id, 0.0), 1e-6, id);
        }
        assertEquals(1, running);
    }
}
