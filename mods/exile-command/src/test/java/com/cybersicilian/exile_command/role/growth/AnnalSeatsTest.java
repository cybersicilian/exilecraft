package com.cybersicilian.exile_command.role.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Annal's {@code annal-seats 1} text read for worldgen (#3197). */
class AnnalSeatsTest {
    static final String TEXT = """
            annal-seats 1
            seat 0 100 -40 living 230
            seat 1 -600 900 ruin 0
            seat 2 2000 2000 none 0
            road 0 3
            """;

    @Test
    void readsSeatsAndRoads() {
        AnnalSeats s = AnnalSeats.parse(TEXT);
        assertEquals(AnnalSeats.Fate.LIVING, s.seat(0).orElseThrow().fate());
        assertEquals(230, s.seat(0).orElseThrow().people());
        assertEquals(1, s.roads().size());
        assertEquals(new AnnalSeats.Road(0, 3), s.roads().get(0));
    }

    @Test
    void aStartNearASeatReadsItsFate() {
        SiteHistory h = AnnalSeats.parse(TEXT).history();
        assertEquals(SiteHistory.Mark.LIVING, h.at(0, 150, 0));
        assertEquals(SiteHistory.Mark.RUIN, h.at(0, -650, 880));
        assertEquals(SiteHistory.Mark.NONE, h.at(0, 100 + AnnalSeats.REACH + 1, -40), "past the reach");
        assertEquals(SiteHistory.Mark.NONE, h.at(0, 2000, 2000), "a seat never settled is no seat");
    }

    @Test
    void aBadLineIsNamed() {
        assertThrows(IllegalArgumentException.class, () -> AnnalSeats.parse("annal-seats 2\n"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AnnalSeats.parse("annal-seats 1\nseat 0 1 2 lost 3\n"));
        assertTrue(e.getMessage().startsWith("line 2"), e.getMessage());
    }
}
