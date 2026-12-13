package com.cybersicilian.exile_wilderness.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The set pieces a seat's history leaves in its capital (#3121), picked on the shipped city styles. */
class CityHistoryTest {
    static final Path DATA = Path.of("src/main/resources/data/exile_wilderness/exile");
    static List<CityPlan> plans;

    @BeforeAll
    static void plan() throws IOException {
        plans = CityDump.planAll(DATA.resolve("capitals"), 2027L);
    }

    @Test
    void noHistoryLeavesNothing() {
        assertTrue(CityHistory.NONE.none());
        for (CityPlan p : plans) {
            assertTrue(CityHistory.NONE.ruined(p).isEmpty());
            assertTrue(CityHistory.NONE.memorial(p).isEmpty());
            assertTrue(CityHistory.NONE.cryptDoor(p).isEmpty());
        }
    }

    @Test
    void aSackedSeatHasARuinedQuarterAndAMemorial() {
        CityHistory sacked = new CityHistory(CityHistory.Fate.SACKED, "", List.of("Kestra II", "Orvan"), "House Vell", false);
        CityHistory razed = new CityHistory(CityHistory.Fate.RAZED, "winter of year 212", List.of(), "", false);
        for (CityPlan p : plans) {
            String id = p.style().id();
            List<Building> few = sacked.ruined(p), many = razed.ruined(p);
            assertFalse(few.isEmpty(), id + ": a sack ruins something");
            assertTrue(few.size() <= CityHistory.SACKED_RUINS && many.size() >= few.size(), id + ": a razing ruins more");
            for (Building b : many) {
                assertFalse(b.seat(p.style()), id + ": the seat is never the ruin");
                assertFalse(b.kind().templated(), id + ": a templated building is laid whole");
            }
            Building first = many.get(0);
            for (Building b : many) {
                assertTrue(Integer.signum(b.rect().cx()) == Integer.signum(first.rect().cx())
                        && Integer.signum(b.rect().cz()) == Integer.signum(first.rect().cz()), id + ": one quarter");
            }
            assertEquals(few, sacked.ruined(p), id + ": the same quarter every time it is asked");
            Optional<int[]> stone = sacked.memorial(p);
            assertTrue(stone.isPresent(), id + ": the memorial has a place");
            assertEquals(CityGrid.PLAZA, p.grid().get(stone.get()[0], stone.get()[1]), id + ": on the plaza");
        }
        assertEquals(List.of("In memory of", "the dead of", "the sack", ""), sacked.inscription().get(0));
        assertEquals(List.of("Kestra II", "Orvan"), sacked.inscription().get(1));
        assertEquals("winter of year 212", razed.inscription().get(0).get(3));
    }

    @Test
    void theCryptOpensOnThePlazaApartFromTheStone() {
        CityHistory both = new CityHistory(CityHistory.Fate.NONE, "", List.of("Orvan"), "House Vell", true);
        for (CityPlan p : plans) {
            String id = p.style().id();
            Optional<int[]> stone = both.memorial(p), door = both.cryptDoor(p);
            assertTrue(stone.isPresent() && door.isPresent(), id + ": a stone for the dead and a door for the crypt");
            assertEquals(CityGrid.PLAZA, p.grid().get(door.get()[0], door.get()[1]), id + ": on the plaza");
            assertTrue(Math.max(Math.abs(door.get()[0] - stone.get()[0]), Math.abs(door.get()[1] - stone.get()[1]))
                    >= CityHistory.APART, id + ": apart from the stone");
            assertTrue(both.ruined(p).isEmpty(), id + ": a seat that stands unsacked has no ruin");
        }
    }
}
