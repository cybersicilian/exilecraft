package com.cybersicilian.exile_legends.reeve;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.ServiceGate;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ReeveRulesTest {
    static final CommodityRegistry GOODS = CommodityRegistry.defaults();

    static Settlement village(int n) {
        Settlement s = new Settlement(UUID.randomUUID(), "Saltmarsh", 0);
        for (int i = 0; i < n; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.tier = Tier.of(n, s.features);
        return s;
    }

    @Test
    void noReeveBelowVillage() {
        Settlement hamlet = village(3);
        assertTrue(ReeveRules.pickReeve(hamlet, Map.of(), null).isEmpty());
        assertTrue(ReeveRules.post(hamlet, GOODS, List.of(), 0, () -> "x").isEmpty());
    }

    @Test
    void theBestThoughtOfIsReeve() {
        Settlement s = village(6);
        Townsperson liked = s.people.get(2);
        liked.relationships.put(UUID.randomUUID(), 40);
        Townsperson neighbourly = s.people.get(4);
        assertEquals(liked.id, ReeveRules.pickReeve(s, Map.of(), null).orElseThrow());
        assertEquals(neighbourly.id, ReeveRules.pickReeve(s, Map.of(neighbourly.id, 9), null).orElseThrow());
        Settlement even = village(6);
        UUID keep = even.people.get(3).id;
        assertEquals(keep, ReeveRules.pickReeve(even, Map.of(), keep).orElseThrow(), "the sitting reeve keeps a tie");
    }

    @Test
    void asksAreForWhatTheTownLacks() {
        Settlement s = village(8);
        for (var c : GOODS.all()) s.market.setStock(c.id(), s.target(c) * 2);
        s.market.setStock("grain", 0);
        s.market.setStock("timber", s.target(GOODS.require("timber")) * 0.5);
        AtomicInteger n = new AtomicInteger();
        List<Ask> asks = ReeveRules.post(s, GOODS, List.of(), 10, () -> "a" + n.incrementAndGet());
        assertEquals(List.of("grain", "timber"), asks.stream().map(a -> a.commodity).toList());
        Ask grain = asks.get(0);
        assertEquals(0, grain.amount % 4);
        assertTrue(grain.amount >= ReeveRules.MIN_AMOUNT && grain.amount <= ReeveRules.MAX_AMOUNT);
        assertEquals(10 + ReeveRules.ASK_DAYS, grain.due);
        List<Ask> open = new ArrayList<>(asks);
        assertTrue(ReeveRules.post(s, GOODS, open, 11, () -> "b").isEmpty(), "never the same thing twice");
        s.market.setStock("stone", 0);
        s.market.setStock("wool", 0);
        assertEquals(1, ReeveRules.post(s, GOODS, open, 11, () -> "c").size(), "at most three stand");
    }

    @Test
    void deliveriesMeetAnAskAndItBecomesAnObjective() {
        Ask a = new Ask("a1", UUID.randomUUID(), "grain", 12, 0, 8);
        assertEquals(5, ReeveRules.deliver(a, 5));
        assertEquals(7, ReeveRules.deliver(a, 64));
        assertEquals(0, ReeveRules.deliver(a, 1));
        assertTrue(a.met());
        assertFalse(a.expired(20));
        ServiceGate.LedgerObjective o = a.asObjective();
        assertEquals("exile_legends:ask/a1", o.detail());
        Ask late = new Ask("a2", UUID.randomUUID(), "grain", 12, 0, 8);
        assertFalse(late.expired(8));
        assertTrue(late.expired(9));
    }

    @Test
    void countsAreWritten() {
        assertEquals("twelve", ReeveRules.words(12));
        assertEquals("twenty-four", ReeveRules.words(24));
        assertEquals("sixty", ReeveRules.words(60));
        assertEquals("128", ReeveRules.words(128));
    }

    @Test
    void theSeasonAsksForWhatItNeedsLaidIn() {
        Settlement s = village(8);
        for (var c : GOODS.all()) s.market.setStock(c.id(), s.target(c) * 2);
        s.market.setStock("grain", s.target(GOODS.require("grain")));   // enough for today, not for the sowing
        int thaw = com.cybersicilian.exile.rules.calendar.Reckonings.FALL.monthIndex("thaw");
        int highsun = com.cybersicilian.exile.rules.calendar.Reckonings.FALL.monthIndex("highsun");
        s.season = com.cybersicilian.exile.rules.sky.LocalSeason.at(thaw * 14 + 3, 45);
        assertEquals(java.util.Optional.of("grain"), ReeveRules.seasonal(s));
        AtomicInteger n = new AtomicInteger();
        List<Ask> asks = ReeveRules.post(s, GOODS, List.of(), 10, () -> "s" + n.incrementAndGet());
        assertEquals(List.of("grain"), asks.stream().map(a -> a.commodity).toList());
        assertEquals(0, asks.get(0).amount % 4);
        assertTrue(ReeveRules.post(s, GOODS, asks, 11, () -> "again").isEmpty(), "one seasonal ask at a time");
        s.season = com.cybersicilian.exile.rules.sky.LocalSeason.at(highsun * 14 + 3, 45);
        assertTrue(ReeveRules.seasonal(s).isEmpty());
        assertTrue(ReeveRules.post(s, GOODS, List.of(), 10, () -> "x").isEmpty(), "Highsun lays nothing in");
        // In the south the same day is half a year on: Cider's, which asks for nothing.
        s.season = com.cybersicilian.exile.rules.sky.LocalSeason.at(thaw * 14 + 3, -45);
        assertTrue(ReeveRules.seasonal(s).isEmpty());
    }
}
