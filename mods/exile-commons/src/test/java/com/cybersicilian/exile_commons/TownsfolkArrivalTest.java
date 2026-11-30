package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.town.Affinities;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Terraria-style arrivals: core trades come for a bedroom and a work site; likes move mood and so prices. */
class TownsfolkArrivalTest {
    private static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    private static final Map<String, Profession> JOBS = Profession.defaults();

    @AfterEach
    void clearLikes() {
        Affinities.setTrades(Map.of());
        Affinities.setSpecialists(Map.of());
    }

    private static Settlement emptyTown(int bedrooms) {
        Settlement s = new Settlement(UUID.randomUUID(), "Test", 1_000);
        s.freeBedrooms = bedrooms;
        return s;
    }

    @Test
    void aFounderComesForABedroomAndAWorkSiteEvenToAnUnfedTown() {
        Settlement s = emptyTown(2);
        s.workSites.add("scribe");
        Settlement.DayReport day = s.step(GOODS, JOBS, UUID::randomUUID);
        Townsperson founder = s.person(day.newcomer().orElseThrow()).orElseThrow();
        assertTrue(founder.founder);
        assertEquals("scribe", founder.profession);
        assertEquals(1, s.freeBedrooms);
    }

    @Test
    void oneFounderPerTradeAndNoneWithoutABedroom() {
        Settlement s = emptyTown(3);
        s.workSites.add("scribe");
        s.step(GOODS, JOBS, UUID::randomUUID);
        assertTrue(s.openTrade().isEmpty());
        assertTrue(s.step(GOODS, JOBS, UUID::randomUUID).newcomer().isEmpty(), "unfed town grows no one else");

        Settlement full = emptyTown(0);
        full.workSites.add("farmer");
        assertTrue(full.step(GOODS, JOBS, UUID::randomUUID).newcomer().isEmpty());
    }

    @Test
    void aSpecialistComesBeforeAFounder() {
        Settlement s = emptyTown(1);
        s.workSites.add("farmer");
        Settlement.DayReport day = s.step(GOODS, JOBS, UUID::randomUUID, () -> Optional.of("exile_frontier:mender"));
        assertEquals("exile_frontier:mender", s.person(day.newcomer().orElseThrow()).orElseThrow().specialist);
    }

    @Test
    void foundersKeepTheirTradeAndAreNeverDrafted() {
        Settlement s = emptyTown(12);
        s.workSites.add("cartographer");
        s.step(GOODS, JOBS, UUID::randomUUID);
        for (int i = 0; i < 10; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        for (int d = 0; d < 5; d++) s.step(GOODS, JOBS, UUID::randomUUID);
        Townsperson founder = s.people.stream().filter(p -> p.founder).findFirst().orElseThrow();
        assertEquals("cartographer", founder.profession);
    }

    @Test
    void likedNeighboursAndLandRaiseMoodDislikedOnesLowerIt() {
        Affinities.setTrades(Map.of("fisher", new Affinities.Affinity(
                Set.of("cook", "#minecraft:is_ocean"), Set.of("butcher", "#c:is_desert"))));
        Settlement s = emptyTown(0);
        Townsperson fisher = new Townsperson(UUID.randomUUID(), null);
        fisher.profession = "fisher";
        s.people.add(fisher);
        assertEquals(0, Affinities.offset(s, fisher), 1e-9);

        Townsperson cook = new Townsperson(UUID.randomUUID(), null);
        cook.profession = "cook";
        s.people.add(cook);
        s.biomes.add("minecraft:is_ocean");
        assertEquals(Affinities.PER_NEIGHBOUR + Affinities.BIOME, Affinities.offset(s, fisher), 1e-9);

        Townsperson butcher = new Townsperson(UUID.randomUUID(), null);
        butcher.profession = "butcher";
        s.people.add(butcher);
        assertEquals(Affinities.BIOME, Affinities.offset(s, fisher), 1e-9);
        assertEquals(0, Affinities.offset(s, cook), 1e-9, "the cook has no likes of its own");
    }

    @Test
    void happinessNamesTheNeighboursAndLandBehindTheMood() {
        Affinities.setTrades(Map.of("fisher", new Affinities.Affinity(
                Set.of("cook", "#minecraft:is_ocean"), Set.of("butcher", "#c:is_desert"))));
        Settlement s = emptyTown(0);
        Townsperson fisher = new Townsperson(UUID.randomUUID(), null);
        fisher.profession = "fisher";
        s.people.add(fisher);
        assertEquals(new Affinities.Feelings(java.util.List.of(), java.util.List.of(), false, false),
                Affinities.feelings(s, fisher));
        for (String trade : new String[]{"cook", "butcher"}) {
            Townsperson t = new Townsperson(UUID.randomUUID(), null);
            t.profession = trade;
            s.people.add(t);
        }
        s.biomes.add("c:is_desert");
        assertEquals(new Affinities.Feelings(java.util.List.of("cook"), java.util.List.of("butcher"), false, true),
                Affinities.feelings(s, fisher));
    }

    @Test
    void aSpecialistsLikesAreFiledUnderItsId() {
        Affinities.setSpecialists(Map.of("exile_frontier:peddler",
                new Affinities.Affinity(Set.of("exile_frontier:wayfinder"), Set.of())));
        Settlement s = emptyTown(0);
        Townsperson peddler = new Townsperson(UUID.randomUUID(), "exile_frontier:peddler");
        s.people.add(peddler);
        s.people.add(new Townsperson(UUID.randomUUID(), "exile_frontier:wayfinder"));
        assertEquals(Affinities.PER_NEIGHBOUR, Affinities.offset(s, peddler), 1e-9);
    }

    @Test
    void waresCostLessFromAHappySeller() {
        assertEquals(100, ShopLots.warePrice(100, 1.0, Mood.priceFactor(50)));
        assertEquals(80, ShopLots.warePrice(100, 1.0, Mood.priceFactor(100)));
        assertEquals(125, ShopLots.warePrice(100, 1.25, Mood.priceFactor(50)));
        assertEquals(1, ShopLots.warePrice(1, 0.1, Mood.priceFactor(100)));
    }
}
