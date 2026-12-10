package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.MoodModifiers;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The economy's first loop end to end (docs/economy.md): who lives in town sets what it wants, and so its prices. */
class TownWantsTest {
    static final Commodity DRINK = new Commodity("drink", 8, 0.1, false, Tier.VILLAGE, CommodityKind.CRAFTED);
    static final Commodity FUEL = new Commodity("fuel", 4, 0.2, false, Tier.HAMLET, CommodityKind.STAPLE);
    static final CommodityRegistry GOODS = new CommodityRegistry().add(DRINK).add(FUEL);

    @BeforeEach
    void table() {
        TownWants.setTable(new Appetites(List.of(
                new Appetites.Basket("trade:miner", new Appetite(Map.of("drink",
                        new Appetite.Portion(0.1, Appetite.Kind.WANT)))),
                new Appetites.Basket("climate:cold", new Appetite(Map.of("fuel",
                        new Appetite.Portion(0.2, Appetite.Kind.NEED)))),
                new Appetites.Basket("child", Appetite.NONE, 0.5))), Set.of());
    }

    @AfterEach
    void reset() {
        TownWants.setTable(Appetites.EMPTY, TownWants.DEFAULT_NEEDS);
    }

    static Settlement village(int farmers) {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 10_000);
        s.tier = Tier.VILLAGE;
        for (int i = 0; i < farmers; i++) s.people.add(person("farmer"));
        return s;
    }

    static Townsperson person(String trade) {
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        p.profession = trade;
        p.purse = 1_000; // enough for their wants; the purse tests set their own
        return p;
    }

    @Test
    void minersMovingInRaiseThePriceTheCounterQuotes() {
        Settlement s = village(6);
        s.market.setStock("drink", 3);
        double before = s.target(DRINK);
        assertEquals(6 * 0.1 * 4, before, 1e-9, "everyone's daily use, four days of it");
        long unitBefore = s.market.price(DRINK, before);
        ShopLots.Lot lotBefore = ShopLots.sells(s.market, DRINK, before, 64, 1.0, TownWants.reserve(s, DRINK)).orElseThrow();

        s.people.add(person("miner"));
        s.people.add(person("miner"));
        double after = s.target(DRINK);
        assertEquals((8 * 0.1 + 2 * 0.1) * 4, after, 1e-9, "a miner wants a drink on top");
        long unitAfter = s.market.price(DRINK, after);
        assertTrue(unitAfter > unitBefore, "the same three casks are dearer with two thirsty miners in town");

        ShopLots.Lot lotAfter = ShopLots.sells(s.market, DRINK, after, 64, 1.0, TownWants.reserve(s, DRINK)).orElseThrow();
        assertTrue((double) lotAfter.copper() / lotAfter.units() > (double) lotBefore.copper() / lotBefore.units(),
                "and the shop counter quotes the higher price");
    }

    @Test
    void aTownOfDeepOnesPricesTheirBasketHigher() {
        TownWants.setTable(new Appetites(List.of(new Appetites.Basket("species:deep_one", new Appetite(Map.of("drink",
                new Appetite.Portion(0.1, Appetite.Kind.WANT)))))), Set.of());
        Settlement s = village(4);
        s.market.setStock("drink", 3);
        long before = s.market.price(DRINK, s.target(DRINK));
        for (Townsperson p : s.people) p.species = "deep_one";
        assertEquals((4 * 0.1 + 4 * 0.1) * 4, s.target(DRINK), 1e-9, "each Deep One wants a drink from their basket on top");
        assertTrue(s.market.price(DRINK, s.target(DRINK)) > before, "and the town prices it higher");
    }

    @Test
    void theShopKeepsADayOfFuelBackButSellsDrinkToTheLast() {
        Settlement s = village(6); // 1.2 fuel a day
        s.market.setStock("fuel", 1.5);
        assertTrue(ShopLots.sells(s.market, FUEL, s.target(FUEL), 64, 1.0).isPresent(), "without a reserve it sells");
        assertTrue(ShopLots.sells(s.market, FUEL, s.target(FUEL), 64, 1.0, TownWants.reserve(s, FUEL)).isEmpty(),
                "the last day's fuel is the town's");
        s.market.setStock("drink", 1);
        assertEquals(0, TownWants.reserve(s, DRINK));
        assertTrue(ShopLots.sells(s.market, DRINK, s.target(DRINK), 64, 1.0, TownWants.reserve(s, DRINK)).isPresent());
    }

    @Test
    void aColdTownNeedsMoreFuelAndFeelsItWhenShort() {
        Settlement s = village(4);
        double mild = s.target(FUEL);
        s.biomes.add("c:is_snowy");
        assertEquals(mild * 2, s.target(FUEL), 1e-9, "the cold doubles the fuel a head");

        s.market.setStock("fuel", 0);
        s.market.setStock("drink", 100);
        TownWants.use(s, GOODS);
        Townsperson p = s.people.get(0);
        assertTrue(MoodModifiers.total(s, p) < 0, "a cold hearth costs mood");

        s.market.setStock("fuel", 100);
        TownWants.use(s, GOODS);
        assertTrue(MoodModifiers.total(s, p) > 0, "a warm hearth and a drink give it back");
    }

    @Test
    void aDearWantIsDrunkLessAndAGlutMore() {
        Settlement s = village(10); // a drink a day, target four
        s.market.setStock("drink", 1);
        double dear = TownWants.use(s, GOODS).taken().get("drink");
        assertTrue(dear < 1 && dear > 0, "short and dear: they drink less than a day's worth");
        s.market.setStock("drink", 100);
        double glut = TownWants.use(s, GOODS).taken().get("drink");
        assertEquals(1.5, glut, 1e-9, "a glut: half again");
    }

    @Test
    void anEmptyPurseBuysNoWantsButTheTownCoversItsNeeds() {
        Settlement s = village(2);
        Townsperson poor = s.people.get(0), rich = s.people.get(1);
        poor.purse = 0;
        s.market.setStock("fuel", 100);
        s.market.setStock("drink", 100);
        long treasury = s.market.treasury();
        TownWants.use(s, GOODS);
        assertEquals(1, TownWants.content(s, poor).needs(), 1e-9, "the town keeps the poor warm");
        assertEquals(0, TownWants.content(s, poor).wants(), 1e-9, "but buys nobody a drink");
        assertTrue(TownWants.content(s, rich).wants() > 0.99, "a full purse drinks");
        assertTrue(TownWants.spentAndAlms(s)[1] > 0, "the poor's fuel is alms");
        assertEquals(treasury + (1_000 - rich.purse), s.market.treasury(), "what the rich spent went to the town");
    }

    @Test
    void wagesComeFromTheTreasuryAndSpendingGoesBack() {
        Commodity grain = new Commodity("grain", 2, 0.5, true, Tier.HAMLET);
        CommodityRegistry goods = new CommodityRegistry().add(DRINK).add(FUEL).add(grain);
        Settlement s = village(4);
        s.people.forEach(p -> p.purse = 0);
        s.market.setStock("fuel", 100);
        s.market.setStock("drink", 100);
        long before = s.market.treasury();
        long wages = TownWants.payWages(s, goods, com.cybersicilian.exile_commons.town.Profession.defaults());
        assertTrue(wages > 0, "farmers earn a wage");
        assertTrue(s.people.stream().allMatch(p -> p.purse > 0));
        TownWants.use(s, goods);
        long purses = s.people.stream().mapToLong(p -> p.purse).sum();
        assertEquals(before, s.market.treasury() + purses, "coins only change hands");
    }

    @Test
    void aShortTreasuryPaysEveryoneTheSameShare() {
        var paid = com.cybersicilian.exile.rules.economy.Households.wages(Map.of("a", 100L, "b", 300L), 200);
        assertEquals(50L, paid.get("a"));
        assertEquals(150L, paid.get("b"));
    }

    @Test
    void aChildGoesThroughHalf() {
        Settlement s = village(2);
        Townsperson child = person(null);
        child.grownOn = 100;
        s.people.add(child);
        assertEquals((2 + 0.5) * 0.2, TownWants.perDay(s, FUEL), 1e-9);
    }

    @Test
    void goodsAboveTheTownsTierAreNotWanted() {
        Settlement s = village(5);
        s.tier = Tier.HAMLET;
        assertEquals(0, s.target(DRINK));
        assertEquals(0, TownWants.reserve(s, DRINK));
    }

    @Test
    void anotherModsTraitsPickTheirBaskets() {
        TownWants.setTable(TownWants.table().with(List.of(new Appetites.Basket("species:test_dwarf",
                new Appetite(Map.of("drink", new Appetite.Portion(0.4, Appetite.Kind.WANT)))))), Set.of());
        Settlement s = village(1);
        Townsperson dwarf = s.people.get(0);
        TownWants.addTraits((town, p) -> p == dwarf ? Set.of("species:test_dwarf") : Set.of());
        assertEquals(0.5, TownWants.perDay(s, DRINK), 1e-9);
    }

    /** A town the database runs takes each person's day from it, so their mood moves with the one economy (#2208). */
    @Test
    void theDatabasesDayMovesMood() {
        Settlement s = village(2);
        Townsperson p = s.people.get(0);
        assertNull(TownWants.content(s, p));
        var met = new com.cybersicilian.exile.rules.economy.Provisioning.Content(0.5, 0, false);
        TownWants.fromSim(s, Map.of(p.id, met), Map.of(), 0);
        assertEquals(met, TownWants.content(s, p));
        TownWants.fromSim(s, Map.of(), Map.of(), 0);
        assertEquals(met, TownWants.content(s, p), "an empty read leaves the last day standing");
    }

    /**
     * A linked town's last day is the database's, good by good, and its shortage streak counts the database's days,
     * once each however often the figures come down, and goes on after a restart (#2862).
     */
    @Test
    void theDatabasesShortagesCountTheirDays() {
        Settlement s = village(2);
        Map<String, Double> noFuel = Map.of("fuel", 0.0, "tools", 1.0);
        TownWants.fromSim(s, Map.of(), noFuel, 10);
        TownWants.fromSim(s, Map.of(), noFuel, 10);
        assertEquals(0.0, TownWants.lastDay(s).met("fuel"), 1e-9);
        assertEquals(Map.of("fuel", 1), TownWants.shortDays(s), "read twice on one day: counted once");
        TownWants.fromSim(s, Map.of(), noFuel, 11);
        TownWants.fromSim(s, Map.of(), noFuel, 12);
        assertEquals(Map.of("fuel", 3), TownWants.shortDays(s));
        Settlement after = village(2);   // the same town loaded again from its ledger
        TownWants.restoreShort(after, TownWants.shortDays(s), TownWants.shortOn(s));
        TownWants.fromSim(after, Map.of(), noFuel, 12);
        assertEquals(Map.of("fuel", 3), TownWants.shortDays(after), "the restart's first read of the same day");
        TownWants.fromSim(after, Map.of(), noFuel, 13);
        assertEquals(Map.of("fuel", 4), TownWants.shortDays(after));
        TownWants.fromSim(after, Map.of(), Map.of("fuel", 0.9), 14);
        assertEquals(Map.of(), TownWants.shortDays(after), "fuel came: the streak ends");
    }
}
