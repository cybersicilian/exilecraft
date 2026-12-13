package com.cybersicilian.exile_wilderness.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The quarters other structures lay through {@code Capitals.lay} (exile/quarters; #2265, #2267), planned on flat
 * ground for several seeds: Thanok's Gilded Hall always has its winch on the ground floor of the hall itself, the
 * warrens always have gangs enough to rise, and Olsyippius keeps the Spire's plot clear in a town round it that has
 * its council hall, market, tavern and granary.
 */
class QuartersPlanTest {
    static final Path DATA = Path.of("src/main/resources/data/exile_wilderness/exile/quarters");
    static final long[] SEEDS = {1L, 99L, 2027L, 4049L, -5L, 123456L};
    /** ThanokRising.GANGS_TO_RISE (Exile Legends): the gangs that must be unchained before the hall can be stormed. */
    static final int GANGS_TO_RISE = 3;

    private static long fits(Building b, String role, boolean groundOnly) {
        return b.rooms().stream().filter(r -> !groundOnly || r.floor() == 0)
                .flatMap(r -> r.fits().stream()).filter(f -> role.equals(f.role())).count();
    }

    @Test
    void theGildedHallHasItsWinchOnItsGroundFloor() throws IOException {
        for (long seed : SEEDS) {
            CityPlan p = CityDump.plan(DATA.resolve("thanok_hall.json"), seed, null);
            Building seat = p.buildings().get(0);
            assertTrue(seat.kind().id().equals("gilded_hall"), "the hall comes first");
            assertEquals(1, (int) fits(seat, "winch", true), "seed " + seed + ": one winch, on the hall's ground floor");
            assertTrue(p.style().radius() <= 36, "the hall fits its spur");
        }
    }

    @Test
    void theWarrensHaveGangsEnoughToRise() throws IOException {
        for (long seed : SEEDS) {
            CityPlan p = CityDump.plan(DATA.resolve("thanok_warrens.json"), seed, null);
            long posts = p.buildings().stream().mapToLong(b -> fits(b, "shackle", false)).sum();
            assertTrue(posts >= GANGS_TO_RISE, "seed " + seed + ": only " + posts + " shackle posts in the warrens");
        }
    }

    @Test
    void olsyippiusKeepsTheSpiresPlotInATownRoundIt() throws IOException {
        for (long seed : SEEDS) {
            CityPlan p = CityDump.plan(DATA.resolve("olsyippius.json"), seed, null);
            Building seat = p.buildings().get(0);
            assertTrue(seat.kind().templated() && seat.rooms().isEmpty(), "the Spire's plot is reserved, not built");
            assertEquals(31, seat.rect().w(), "the plot is the needle's foot across");
            assertEquals(31, seat.rect().d(), "the plot is the needle's foot deep");
            assertEquals(8, p.style().layout().step(), "one step of eight: OlsyippiusPlan.BASE is CITY + 8");
            assertEquals(62, p.style().radius(), "OlsyippiusPlan.CITY_RADIUS");
            assertTrue(p.buildings().size() >= 20, "seed " + seed + ": a town of " + p.buildings().size());
            assertTrue(p.gates().size() >= 4, "a gate at each ramp's head");
        }
    }

    /** #3460: at this size the planner used to find no plot for the free port's civic houses. */
    @Test
    void olsyippiusHasItsCouncilHallMarketTavernAndGranary() throws IOException {
        for (long seed : SEEDS) {
            CityPlan p = CityDump.plan(DATA.resolve("olsyippius.json"), seed, null);
            for (String kind : new String[] {"council_hall", "market_hall", "tavern", "granary"}) {
                assertTrue(p.buildings().stream().anyMatch(b -> b.kind().id().equals(kind)),
                        "seed " + seed + ": no plot for " + kind);
            }
        }
    }
}
