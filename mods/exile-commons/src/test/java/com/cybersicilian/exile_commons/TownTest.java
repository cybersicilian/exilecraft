package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.ServiceGate;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TownTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    private static final Map<String, Profession> JOBS = Profession.defaults();

    private static Settlement village(int people) {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 1_000);
        for (int i = 0; i < people; i++) {
            s.people.add(new Townsperson(UUID.randomUUID(), null));
        }
        return s;
    }

    @Test
    void eachSpeciesCountsOnceTowardPrestige() {
        Settlement s = village(0);
        assertEquals(0, s.prestige());
        assertTrue(s.exhibit("minecraft:zombie"));
        assertEquals(1, s.prestige());
        assertFalse(s.exhibit("minecraft:zombie"), "a second zombie exhibit is no new donation");
        assertEquals(1, s.prestige());
        assertTrue(s.exhibit("minecraft:spider"));
        assertEquals(2, s.prestige());
    }

    @Test
    void richesAreWhatATownHoldsAboveItsNeeds() {
        Settlement s = village(10);
        s.market.addTreasury(-s.market.treasury());
        GOODS.all().forEach(c -> s.market.setStock(c.id(), s.target(c)));
        assertEquals(0, s.riches(GOODS), 1e-9, "at target with an empty treasury");
        s.market.setStock("grain", 0);
        assertEquals(0, s.riches(GOODS), 1e-9, "a want takes nothing off another good's hoard");
        s.market.addTreasury(300);
        s.market.addStock("tools", 5);
        assertEquals(300 + 5 * GOODS.require("tools").baseValue(), s.riches(GOODS), 1e-9);
    }

    @Test
    void aTownsGroundIsAColumnNotASphere() {
        int r = TownGround.RADIUS;
        assertTrue(TownGround.inColumn(0, 0, r - 1, 0));
        assertTrue(TownGround.inColumn(10, 10, 10 + 60, 10 + 60));
        assertFalse(TownGround.inColumn(0, 0, r, 1));
    }

    @Test
    void aTownsGroundGrowsWithItsTier() {
        // #2977: a hamlet holds 96 blocks, each tier past it 32 more; a city's ground takes in what a hamlet's can't.
        assertEquals(TownGround.RADIUS, TownGround.radius(Tier.HAMLET.ordinal()));
        for (Tier t : Tier.values())
            if (t.ordinal() > 0) assertTrue(TownGround.radius(t.ordinal()) > TownGround.radius(t.ordinal() - 1));
        assertEquals(TownGround.radius(Tier.CITY.ordinal()), TownGround.MAX_RADIUS);
        int far = TownGround.RADIUS + 20;
        assertFalse(TownGround.inColumn(0, 0, far, 0, TownGround.radius(Tier.HAMLET.ordinal())));
        assertTrue(TownGround.inColumn(0, 0, far, 0, TownGround.radius(Tier.VILLAGE.ordinal())));
    }

    @Test
    void aWeightedNeedMovesMoodMoreThanAnEvenOne() {
        Needs even = new Needs(), wary = new Needs();
        wary.weights = new Needs.Weights(1, 1, 1, 2, 1);   // a Wayfinder minds safety
        assertEquals(even.mood(), wary.mood(), 1e-9);    // all needs at 50: weights change nothing
        even.safety = wary.safety = 0;
        assertTrue(wary.mood() < even.mood(), "the danger weighs more on the wary");
        Needs.weightsOf = id -> "exile_frontier:wayfinder".equals(id) ? wary.weights : Needs.Weights.EVEN;
        try {
            assertEquals(wary.weights, new Townsperson(UUID.randomUUID(), "exile_frontier:wayfinder").needs.weights);
            assertEquals(Needs.Weights.EVEN, new Townsperson(UUID.randomUUID(), null).needs.weights);
        } finally {
            Needs.weightsOf = id -> Needs.Weights.EVEN;
        }
    }

    @Test
    void poweredGuardGolemsRaiseSafetyUpToACap() {
        Settlement s = village(1);
        assertEquals(50, s.safetyWithGuards(), 1e-9);
        s.guards = 2;
        assertEquals(60, s.safetyWithGuards(), 1e-9);
        s.guards = 40;
        assertEquals(75, s.safetyWithGuards(), 1e-9);
        s.safety = 95;
        assertEquals(100, s.safetyWithGuards(), 1e-9);
    }

    @Test
    void moodSetsPricesAndWork() {
        assertEquals(0.8, Mood.priceFactor(100), 1e-9);
        assertEquals(1.2, Mood.priceFactor(0), 1e-9);
        assertEquals(0, Mood.outputFactor(10));
        assertEquals(1.5, Mood.outputFactor(100), 1e-9);
        assertEquals(Mood.Band.CONTENT, Mood.band(50));
    }

    @Test
    void starvingTownGetsUnhappyAndFedTownGrows() {
        Settlement hungry = village(4);
        hungry.freeBedrooms = 2;
        for (int d = 0; d < 6; d++) {
            hungry.step(GOODS, JOBS, UUID::randomUUID);
        }
        assertTrue(hungry.averageMood() < 40, "no food drags mood down: " + hungry.averageMood());
        assertEquals(4, hungry.population(), "a starving town doesn't grow");

        Settlement fed = village(4);
        fed.freeBedrooms = 1;
        fed.market.setStock("meals", 100);
        fed.market.setStock("grain", 100);
        fed.market.setStock("meat", 50);
        fed.market.setStock("produce", 50);
        fed.market.setStock("tools", 10);
        fed.safety = 80;
        fed.community = 80;
        Settlement.DayReport r = null;
        for (int d = 0; d < 3 && fed.population() == 4; d++) {
            r = fed.step(GOODS, JOBS, UUID::randomUUID);
        }
        assertEquals(5, fed.population());
        assertNotNull(r);
        assertEquals(0, fed.freeBedrooms);
    }

    @Test
    void dailyArrivalChoosesAtMostOneSpecialistAndReservesOneBedroom() {
        Settlement s = village(1);
        s.freeBedrooms = 2;
        s.market.setStock("meals", 100);
        s.market.setStock("grain", 100);
        s.safety = 100;
        s.community = 100;
        UUID id = UUID.randomUUID();
        Settlement.DayReport report = s.step(GOODS, JOBS, () -> id,
                () -> Optional.of("exile_frontier:wayfinder"));
        assertEquals(Optional.of(id), report.newcomer());
        assertEquals(2, s.population());
        assertEquals(1, s.freeBedrooms);
        Townsperson arrival = s.person(id).orElseThrow();
        assertEquals("exile_frontier:wayfinder", arrival.specialist);
        assertTrue(arrival.spawnPending);
    }

    @Test
    void shortagePullsWorkersIntoTheJobThatPays() {
        Settlement s = village(3);
        s.rooms.put(RoomType.FARMHOUSE, 2);
        s.rooms.put(RoomType.KITCHEN, 1);
        s.market.setStock("meals", 100); // meals glutted
        s.market.setStock("grain", 0);   // grain scarce
        s.step(GOODS, JOBS, UUID::randomUUID);
        // Food is scarce except meals, so everyone with a seat takes a farmhouse job, and nobody cooks.
        long farmhands = s.people.stream()
                .filter(p -> p.profession != null && JOBS.get(p.profession).workRoom() == RoomType.FARMHOUSE).count();
        assertEquals(3, farmhands);
        assertTrue(s.people.stream().noneMatch(p -> "cook".equals(p.profession)), "meals are glutted, so nobody cooks");
        assertTrue(s.people.stream().noneMatch(p -> "smith".equals(p.profession)), "no workshop, no smiths");
    }

    @Test
    void workersProduceAndLevel() {
        Settlement s = village(1);
        s.rooms.put(RoomType.FARMHOUSE, 1);
        Townsperson p = s.people.get(0);
        p.profession = "farmer";
        s.market.setStock("meals", 50);
        s.step(GOODS, JOBS, UUID::randomUUID);
        assertTrue(p.skillXp.getOrDefault("farming", 0L) > 0);
        assertTrue(s.market.stock("grain") > 0);
        assertEquals(1, Profession.levelForXp(0));
        assertEquals(2, Profession.levelForXp(Profession.xpForLevel(2)));
        assertTrue(Profession.xpForLevel(99) > 10_000_000);
    }

    @Test
    void unhappyPeopleMigrateToABetterTownInRange() {
        Migration.Place home = new Migration.Place(UUID.randomUUID(), 0, 0, 25, 0);
        Migration.Place near = new Migration.Place(UUID.randomUUID(), 300, 0, 60, 1);
        Migration.Place far = new Migration.Place(UUID.randomUUID(), 800, 0, 90, 3);
        Migration.Place full = new Migration.Place(UUID.randomUUID(), 100, 0, 95, 0);
        assertEquals(near.id(), Migration.destination(home, List.of(near, far, full), Set.of()).orElseThrow().id());
        assertEquals(far.id(), Migration.destination(home, List.of(near, far, full), Set.of(far.id())).orElseThrow().id());
        assertTrue(Migration.destination(near, List.of(home), Set.of()).isEmpty());
    }

    @Test
    void migrantsPreferATownTheirsStandsWellWith() {
        Migration.Place home = new Migration.Place(UUID.randomUUID(), 0, 0, 20, 0);
        Migration.Place happier = new Migration.Place(UUID.randomUUID(), 200, 0, 60, 1);
        Migration.Place friend = new Migration.Place(UUID.randomUUID(), 300, 0, 55, 1);
        Migration.Place gloomy = new Migration.Place(UUID.randomUUID(), 100, 0, 25, 1);
        List<Migration.Place> all = List.of(happier, friend, gloomy);
        assertEquals(happier.id(), Migration.destination(home, all, Set.of(), (a, b) -> 0).orElseThrow().id());
        Migration.Ties aided = (a, b) -> b.equals(friend.id()) || a.equals(friend.id()) ? 20 : 0;
        assertEquals(friend.id(), Migration.destination(home, all, Set.of(), aided).orElseThrow().id());
        Migration.Ties fond = (a, b) -> b.equals(gloomy.id()) ? 1000 : 0;
        assertEquals(happier.id(), Migration.destination(home, all, Set.of(), fond).orElseThrow().id(),
                "standing never makes a town that isn't better enough a destination");
    }

    @Test
    void feelingsFadeDailyExceptForABond() {
        Settlement s = new Settlement(UUID.randomUUID(), "Fadewick", 0);
        Townsperson ada = new Townsperson(UUID.randomUUID(), null);
        s.people.add(ada);
        UUID friend = UUID.randomUUID(), foe = UUID.randomUUID(), spouse = UUID.randomUUID();
        ada.relationships.put(friend, 30);
        ada.relationships.put(foe, -1);
        ada.relationships.put(spouse, 95);
        Relationship.Bond before = Relationship.bond;
        Relationship.bond = (person, player) -> player.equals(spouse);
        try {
            s.drift();
        } finally {
            Relationship.bond = before;
        }
        assertEquals(29, ada.relationship(friend));
        assertFalse(ada.relationships.containsKey(foe), "a feeling faded to neutral is forgotten");
        assertEquals(95, ada.relationship(spouse));
    }

    @Test
    void aWonOverPrejudiceStaysWonOver() {   // an Illager's "won't serve you until you win them over"
        Settlement s = new Settlement(UUID.randomUUID(), "Witchshaw", 0);
        Townsperson ada = new Townsperson(UUID.randomUUID(), null);
        s.people.add(ada);
        UUID won = UUID.randomUUID(), notYet = UUID.randomUUID();
        ada.relationships.put(won, Relationship.Level.WARY.from + 2);
        ada.relationships.put(notYet, -59);
        Relationship.FirstImpression before = Relationship.firstImpression;
        Relationship.firstImpression = (person, player) -> -60;
        try {
            for (int day = 0; day < 10; day++) s.drift();
            assertEquals(Relationship.Level.WARY.from, ada.relationship(won), "fades to wary, not back to hostile");
            assertFalse(ada.relationships.containsKey(notYet), "short of wary it fades back to the prejudice");
            assertEquals(-60, ada.relationship(notYet));
        } finally {
            Relationship.firstImpression = before;
        }
    }

    @Test
    void tradeWarmthGrowsGoodFeelingsOnly() {   // #1266: trade.relationships, 0.5 at level 99
        assertEquals(12, Relationship.apply(0, Relationship.Event.WORK_ORDER_DONE, 0.5, 0.99), "8 grows to 12");
        assertEquals(2, Relationship.apply(0, Relationship.Event.TRADE, 0.5, 0.4), "1.5: the half is a chance of one more");
        assertEquals(1, Relationship.apply(0, Relationship.Event.TRADE, 0.5, 0.6));
        assertEquals(1, Relationship.apply(0, Relationship.Event.TRADE, 0, 0), "no skill, no change");
        assertEquals(-40, Relationship.apply(0, Relationship.Event.HARMED, 0.5, 0), "harm is never scaled");
        assertEquals(29, Relationship.apply(30, Relationship.Event.DAILY_DRIFT, 0.5, 0), "nor the fade");
        assertEquals(100, Relationship.apply(95, Relationship.Event.RELIEF, 0.5, 0), "still capped");

        UUID player = UUID.randomUUID();
        Townsperson smith = new Townsperson(UUID.randomUUID(), null);
        java.util.function.ToDoubleFunction<UUID> before = Relationship.warmth;
        Relationship.warmth = p -> p.equals(player) ? 0.5 : 0;
        try {
            smith.feel(player, Relationship.Event.WORK_ORDER_DONE);
            smith.feel(UUID.randomUUID(), Relationship.Event.WORK_ORDER_DONE);
        } finally {
            Relationship.warmth = before;
        }
        assertEquals(12, smith.relationship(player), "feel reads the player's warmth");
    }

    @Test
    void relationshipsMoveAndGateService() {
        UUID player = UUID.randomUUID();
        Townsperson smith = new Townsperson(UUID.randomUUID(), "exile_frontier:tinker_smith");
        smith.feel(player, Relationship.Event.WORK_ORDER_DONE);
        smith.feel(player, Relationship.Event.WORK_ORDER_DONE);
        assertEquals(16, smith.relationship(player));
        assertEquals(Relationship.Level.NEUTRAL, Relationship.level(16));
        assertEquals(0.8, Relationship.priceFactor(100), 1e-9);

        List<ServiceGate.Condition> gate = List.of(
                new ServiceGate.LedgerObjective("built_smeltery"),
                new ServiceGate.MinRelationship(Relationship.Level.FRIENDLY));
        ServiceGate.Context noSmeltery = ctx(16, false, 10);
        assertEquals("objective", ServiceGate.firstUnmet(gate, noSmeltery).orElseThrow().reasonKey());
        assertEquals("relationship", ServiceGate.firstUnmet(gate, ctx(16, true, 10)).orElseThrow().reasonKey());
        assertTrue(ServiceGate.firstUnmet(gate, ctx(30, true, 10)).isEmpty());
        assertEquals(ServiceGate.NOT_HOSTILE, ServiceGate.firstUnmet(List.of(), ctx(-60, true, 10)).orElseThrow());

        List<ServiceGate.Condition> cook = List.of(new ServiceGate.TownStock("meals", 2));
        assertTrue(ServiceGate.firstUnmet(cook, ctx(0, true, 1.5)).isPresent());
        assertTrue(ServiceGate.firstUnmet(cook, ctx(0, true, 2.5)).isEmpty());
    }

    private static ServiceGate.Context ctx(int rel, boolean objective, double days) {
        return new ServiceGate.Context() {
            public int relationship() {
                return rel;
            }

            public boolean objectiveDone(String o) {
                return objective;
            }

            public double daysOfStock(String c) {
                return days;
            }
        };
    }

    @Test
    void removingAPersonFreesTheirBedroom() {
        Settlement s = village(2);
        UUID id = s.people.get(0).id;
        assertTrue(s.remove(id).isPresent());
        assertEquals(1, s.freeBedrooms);
        assertEquals(Optional.empty(), s.person(id));
    }
}
