package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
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
    void breadMadeWithNoneEatenShowsSurplus() {
        CommodityRegistry goods = new CommodityRegistry();
        goods.register(new Commodity("bread", 4, 0.0, false, Tier.HAMLET));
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
        goods.register(new Commodity("cloth", 8, 1.0, false, Tier.HAMLET));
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

        List<ChainReadout.Row> rows = ChainReadout.of(s, goods, jobs);
        ChainReadout.Row ore = rows.stream().filter(r -> r.good().equals("ore")).findFirst().orElseThrow();
        ChainReadout.Row ingots = rows.stream().filter(r -> r.good().equals("ingots")).findFirst().orElseThrow();
        assertTrue(ingots.made() > 0, "smith makes ingots");
        assertTrue(ore.used() > 0, "smith uses ore");
        assertEquals("miner", ore.openTrade(), "ore deficit points to miner");
    }
}
