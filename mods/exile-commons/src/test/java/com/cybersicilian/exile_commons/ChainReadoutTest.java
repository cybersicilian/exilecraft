package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ChainReadout} (docs/plans/command-post-rts.md §8 phase 6, #753): a town with bread made and
 * none eaten shows a surplus, a town lacking cloth shows the open trade, and craft inputs count toward daily use.
 */
class ChainReadoutTest {
    @Test
    void lowHouseholdCoverageAndAFullStoreCanCoexist() {
        CommodityRegistry goods = new CommodityRegistry();
        goods.add(new Commodity("cloth", 8, 1.0, false, Tier.HAMLET));
        Settlement s = new Settlement(UUID.randomUUID(), "Loomstead", 100);
        s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.market.setStock("cloth", 200);
        var unobserved = ChainReadout.of(s, goods, Map.of()).getFirst();
        assertEquals(-1, unobserved.metPercent());
        TownWants.fromSim(s, Map.of(), Map.of("cloth", 0.42), 7);
        var last = ChainReadout.of(s, goods, Map.of()).getFirst();
        assertEquals(42, last.metPercent());
        assertEquals(0, last.supply(), "a bad day is never a reason to load unneeded stock");
        assertEquals(200, last.stock());
        TownWants.fromSim(s, Map.of(), Map.of("cloth", 1.0), 8);
        var recovered = ChainReadout.of(s, goods, Map.of()).getFirst();
        assertEquals(100, recovered.metPercent());
        assertEquals(0, recovered.shortDays());
    }

    @Test
    void breadMadeWithNoneEatenShowsSurplus() {
        CommodityRegistry goods = new CommodityRegistry();
        goods.add(new Commodity("bread", 4, 0.0, false, Tier.HAMLET));
        Map<String, Profession> jobs = Map.of(
                "baker", new Profession("baker", RoomType.KITCHEN, "bread", 3.0, Map.of(), "cooking"));

        Settlement s = new Settlement(UUID.randomUUID(), "Millford", 100);
        s.rooms.put(RoomType.KITCHEN, 1);
        Townsperson baker = new Townsperson(UUID.randomUUID(), null);
        baker.profession = "baker";
        s.people.add(baker);

        List<ChainReadout.Row> rows = ChainReadout.of(s, goods, jobs);
        ChainReadout.Row bread = rows.stream().filter(r -> r.good().equals("bread")).findFirst().orElseThrow();
        assertTrue(bread.made() > 0, "baker produces bread");
        assertEquals(0.0, bread.used(), 1e-6, "none eaten");
        assertTrue(bread.surplus(), "bread should show a surplus");
        assertEquals(1, bread.makers(), "one baker making bread");
        assertEquals("", bread.openTrade(), "surplus good needs no open trade");
    }

    @Test
    void townLackingClothShowsOpenTrade() {
        CommodityRegistry goods = new CommodityRegistry();
        goods.add(new Commodity("cloth", 8, 1.0, false, Tier.HAMLET));
        Map<String, Profession> jobs = Map.of(
                "weaver", new Profession("weaver", RoomType.WORKSHOP, "cloth", 2.0, Map.of(), "tailoring"));

        Settlement s = new Settlement(UUID.randomUUID(), "Loomstead", 100);
        s.rooms.put(RoomType.WORKSHOP, 1);
        s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.people.add(new Townsperson(UUID.randomUUID(), null));

        List<ChainReadout.Row> rows = ChainReadout.of(s, goods, jobs);
        ChainReadout.Row cloth = rows.stream().filter(r -> r.good().equals("cloth")).findFirst().orElseThrow();
        assertEquals(0.0, cloth.made(), 1e-6);
        assertTrue(cloth.used() > 0, "townspeople want cloth");
        assertTrue(cloth.deficit(), "lacking cloth should show a deficit");
        assertEquals(0, cloth.makers());
        assertEquals("weaver", cloth.openTrade(), "open trade should name the cloth maker");
    }

    @Test
    void craftInputsCountTowardDailyUse() {
        CommodityRegistry goods = CommodityRegistry.defaults();
        Map<String, Profession> jobs = Profession.defaults();

        Settlement s = new Settlement(UUID.randomUUID(), "Ironford", 200);
        s.rooms.put(RoomType.WORKSHOP, 1);
        Townsperson smith = new Townsperson(UUID.randomUUID(), null);
        smith.profession = "smith";
        s.people.add(smith);

        s.market.setStock("ore", 5);
        s.market.setStock("fuel", 5);
        List<ChainReadout.Row> rows = ChainReadout.of(s, goods, jobs);
        ChainReadout.Row ore = rows.stream().filter(r -> r.good().equals("ore")).findFirst().orElseThrow();
        ChainReadout.Row ingots = rows.stream().filter(r -> r.good().equals("ingots")).findFirst().orElseThrow();
        assertTrue(ingots.made() > 0, "smith makes ingots");
        assertTrue(ore.used() > 0, "smith uses ore");
        assertEquals("miner", ore.openTrade(), "ore deficit points to miner");
    }

    private final CommodityRegistry goods = CommodityRegistry.defaults();
    private final Map<String, Profession> jobs = Profession.defaults();
    private final Settlement town = new Settlement(UUID.randomUUID(), "Stoneford", 200);

    private Townsperson hire(String job) {
        var p = new Townsperson(UUID.randomUUID(), null);
        p.profession = job;
        town.people.add(p);
        return p;
    }

    private ChainReadout.Row row(String good) {
        return ChainReadout.of(town, goods, jobs).stream().filter(r -> r.good().equals(good)).findFirst().orElseThrow();
    }

    @Test
    void resupplyEnablesRealProductionAndInspectionSpendsNothing() {
        town.rooms.put(RoomType.WORKSHOP, 1);
        Townsperson smith = hire("smith");
        assertEquals(0.0, row("ingots").made());
        assertEquals(0, row("ingots").makers());
        assertEquals(SupplyCause.INPUT, row("ingots").cause());
        assertEquals("fuel", row("ingots").focus());
        town.market.addStock("fuel", row("fuel").supply());
        assertEquals("ore", row("ingots").focus());
        var order = row("ore");
        assertTrue(order.supply() > 0);
        assertEquals(0, order.load(64, order.supply()));
        assertEquals(1, order.load(1, 0));
        town.market.addStock("ore", order.load(64, 0));
        var opening = Map.copyOf(town.market.stockView());
        var xp = Map.copyOf(smith.skillXp);
        double next = row("ingots").made();
        assertTrue(next > 0);
        assertEquals(0, row("ore").supply());
        assertEquals(opening, town.market.stockView());
        assertEquals(xp, smith.skillXp);
        assertEquals(200, town.market.treasury());
        assertFalse(town.workedToday(smith.id), "a read cannot qualify a worker for a firm payout");
        assertEquals(next, town.step(goods, jobs, UUID::randomUUID).produced().get("ingots"), 1e-6);
        assertTrue(town.workedToday(smith.id), "the real shift still qualifies");
    }

    @Test
    void twoOccupationsShareAWorkshopAndRealWorkIsNotCountedTwice() {
        town.rooms.put(RoomType.WORKSHOP, 1);
        hire("smith");
        hire("miner");
        hire("builder");
        town.market.setStock("timber", 16);
        assertEquals(SupplyCause.ROOM, row("furniture").cause());
        assertEquals("workshop", row("furniture").subject());
        assertEquals(0.0, row("furniture").made());
        var was = Settlement.REAL_WORK;
        try {
            Settlement.REAL_WORK = (s, j) -> j.equals("miner");
            assertEquals(SupplyCause.PHYSICAL, row("ore").cause());
            assertEquals(0.0, row("ore").made());
            assertTrue(row("furniture").made() > 0);
        } finally { Settlement.REAL_WORK = was; }
    }

    @Test
    void sharedInputsAreCountedOnceAndWorkersCannotSpendAnOreTwice() {
        town.rooms.put(RoomType.WORKSHOP, 1);
        hire("smith");
        hire("smith");
        town.market.setStock("ore", .5);
        town.market.setStock("fuel", 10);
        double need = row("ore").used();
        assertEquals(.5, row("ingots").made(), 1e-6);
        assertEquals((int) Math.ceil(need - .5), row("ore").supply());
        assertEquals((int) Math.ceil(need), row("ore").reserve());
        town.market.addStock("ore", row("ore").supply());
        assertEquals(2, row("ingots").makers());
        assertEquals(0, row("ore").supply());
    }

    @Test
    void aPreviousRecipeFeedsALaterRecipeInRosterOrder() {
        town.rooms.put(RoomType.WORKSHOP, 1);
        hire("smith");
        hire("mechanic");
        town.market.setStock("ore", 1);
        town.market.setStock("fuel", 1);
        double amount = row("create_parts").made();
        assertTrue(amount > 0);
        assertEquals(0, row("ingots").supply());
        assertEquals(amount, town.step(goods, jobs, UUID::randomUUID).produced().get("create_parts"), 1e-6);
    }

    @Test
    void noWorkerIsDifferentFromNoRoomAndAClosedPost() {
        hire(null);
        assertEquals(SupplyCause.ROOM, row("grain").cause());
        town.rooms.put(RoomType.FARMHOUSE, 1);
        assertEquals(SupplyCause.STAFF, row("grain").cause());
        town.jobs.close("farmer", true);
        assertEquals(SupplyCause.CLOSED, row("grain").cause());
    }

    @Test
    void aPreserverLeavesHouseholdStoresAndAccountsForSpoilage() {
        var registry = new CommodityRegistry()
                .add(new Commodity("fruit", 2, 1, true, Tier.HAMLET,
                        com.cybersicilian.exile_commons.economy.CommodityKind.STAPLE, .25, List.of()))
                .add(new Commodity("jam", 3, 0, false, Tier.HAMLET));
        var trades = Map.of("preserver", new Profession("preserver", RoomType.KITCHEN, "jam", 2,
                Map.of("fruit", 1.0), "cooking", null, true));
        town.rooms.put(RoomType.KITCHEN, 1);
        hire("preserver");
        double target = town.target(registry.require("fruit"));
        town.market.setStock("fruit", target);
        var rows = ChainReadout.of(town, registry, trades);
        assertEquals(0.0, rows.stream().filter(r -> r.good().equals("jam")).findFirst().orElseThrow().made());
        var fruit = rows.stream().filter(r -> r.good().equals("fruit")).findFirst().orElseThrow();
        assertTrue(fruit.supply() > 2);
        town.market.addStock("fruit", fruit.supply());
        var preview = ChainReadout.of(town, registry, trades);
        assertEquals(0, preview.stream().filter(r -> r.good().equals("fruit")).findFirst().orElseThrow().supply());
        double made = preview.stream().filter(r -> r.good().equals("jam")).findFirst().orElseThrow().made();
        assertTrue(made > 0);
        assertEquals(made, town.step(registry, trades, UUID::randomUUID).produced().get("jam"), 1e-6);
    }
}
