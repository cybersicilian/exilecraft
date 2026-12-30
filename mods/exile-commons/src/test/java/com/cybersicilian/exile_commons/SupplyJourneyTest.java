package com.cybersicilian.exile_commons;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Terms;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A closed border, an export order and a delivery each change a different part of the same smith's day. */
class SupplyJourneyTest {
    private final CommodityRegistry goods = CommodityRegistry.defaults();
    private final Map<String, Profession> jobs = Profession.defaults();

    private static Settlement village(String name) {
        Settlement s = new Settlement(UUID.randomUUID(), name, 1_000);
        s.tier = Tier.VILLAGE;
        for (int i = 0; i < 10; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        return s;
    }

    private ChainReadout.Row row(Settlement town, String id) {
        return ChainReadout.of(town, goods, jobs).stream().filter(r -> r.good().equals(id)).findFirst().orElseThrow();
    }

    @Test void releasingSurplusAllowsAHauledInputAndTheLastDeliveryRestartsProduction() {
        Market.setPriceLevel(1);
        Settlement mine = village("Quarry"), forge = village("Forge");
        forge.rooms.put(RoomType.WORKSHOP, 1);
        var smith = forge.people.getFirst();
        smith.profession = "smith";
        mine.market.setStock("ore", 100);
        mine.setKeep("ore", Settlement.KEEP_ALL);
        var ore = goods.require("ore");
        var a = TownTrade.stall(mine);
        var b = TownTrade.stall(forge);
        var road = new Transport.Link(mine.id, forge.id, 300);
        road.built = Transport.Kind.ROAD;
        assertTrue(TownTrade.haul(road, a, b, goods, Terms.FREE).isEmpty(), "the town retained its ore");
        var release = ExportPlan.release("ore", mine.keep(ore), mine.market.stock("ore"), mine.target(ore),
                row(mine, "ore").reserve(), forge.target(ore) - forge.market.stock("ore")).orElseThrow();
        assertTrue(release.change().apply(mine, ore));
        assertFalse(release.change().apply(mine, ore), "another officer already released it");
        assertTrue(TownTrade.haul(road, a, b, goods, Terms.CLOSED).isEmpty(), "a decree cannot bypass the border");
        assertEquals(100, mine.market.stock("ore"));
        assertEquals(0, row(forge, "ingots").made());

        var shipments = TownTrade.haul(road, a, b, goods, Terms.FREE);
        assertEquals(1, shipments.size());
        var cargo = shipments.getFirst();
        assertEquals("ore", cargo.commodity());
        assertEquals(release.extra(), cargo.units());
        assertEquals(cargo.received(), forge.market.stock("ore"), 1e-6);
        assertEquals(100 - cargo.units(), mine.market.stock("ore"), 1e-6);
        assertTrue(cargo.paid() > 0 && cargo.owed() == 0);
        assertEquals(2_000, mine.market.treasury() + forge.market.treasury());

        var stalled = row(forge, "ingots");
        assertEquals(SupplyCause.INPUT, stalled.cause());
        assertEquals("fuel", stalled.subject());
        var order = row(forge, stalled.subject());
        int carried = order.load(64, 0);
        assertTrue(carried > 0 && carried < 64);
        // The Export Post settles one unit at a time and changes the price after each sale.
        long before = forge.market.treasury(), paid = 0;
        for (int i = 0; i < carried; i++) {
            var fuel = goods.require("fuel");
            var done = forge.market.sellToTown(fuel, 1, forge.target(fuel), 1);
            assertEquals(1, done.units());
            paid += done.coins();
        }
        assertEquals(before, forge.market.treasury() + paid);
        assertEquals(0, row(forge, "fuel").supply());
        double expected = row(forge, "ingots").made();
        assertTrue(expected > 0);
        assertFalse(forge.workedToday(smith.id));
        assertEquals(expected, forge.step(goods, jobs, UUID::randomUUID).produced().get("ingots"), 1e-6);
        assertTrue(forge.workedToday(smith.id));
    }
}
