package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** The register of place names: no two owners hold one name (Ian, 2026-12-01). */
class NameBookTest {
    private static IntFunction<NameBook.Named> draws(String... names) {
        return roll -> new NameBook.Named("s" + roll, names[Math.min(roll, names.length - 1)]);
    }

    @Test
    void aTakenNameSendsTheNextOwnerToItsNextDraw() {
        NameBook book = new NameBook();
        assertEquals("Ashbourne", book.claim("water:1", draws("Ashbourne", "Elmbourne")).name());
        NameBook.Named second = book.claim("water:2", draws("ashbourne", "Elmbourne"));
        assertEquals("Elmbourne", second.name(), "case aside, Ashbourne is taken");
        assertEquals("s1", second.stem(), "the stem goes with the draw");
    }

    @Test
    void anOwnerKeepsItsNameAndFindsItsStemAgain() {
        NameBook book = new NameBook();
        book.claim("land:a", draws("Kesh Isle"));
        book.claim("land:b", draws("Kesh Isle", "Oris Isle"));
        NameBook again = new NameBook();
        again.load(book.entries());
        assertEquals(new NameBook.Named("s1", "Oris Isle"), again.claim("land:b", draws("Kesh Isle", "Oris Isle")));
        assertEquals("Kesh Isle", again.claim("land:a", draws("Oris Isle")).name(), "a saved name stands");
    }

    @Test
    void anOwnerOutOfDrawsTakesANumeral() {
        NameBook book = new NameBook();
        book.claim("a", draws("Oak Skerry"));
        assertEquals("Oak Skerry II", book.claim("b", draws("Oak Skerry")).name());
        assertEquals("Oak Skerry III", book.claim("c", draws("Oak Skerry")).name());
    }

    @Test
    void namesHeldElsewhereAndReservedAreNotTaken() {
        NameBook book = new NameBook();
        book.takenElsewhere(n -> NameBook.key(n).equals("ashford"));
        assertEquals("Ashwick", book.claim("site:1", draws("Ashford", "Ashwick")).name(), "a town has Ashford");
        book.claim("region:1", draws("Boundary Seas"));
        book.reserve("region:boundary_seas", "Boundary Seas");
        assertEquals("Marl Sea", book.claim("region:1", draws("Boundary Seas", "Marl Sea")).name(),
                "the reserved name moves its earlier holder on");
        assertFalse(book.free("Boundary Seas", "region:1"));
        assertTrue(book.free("Boundary Seas", "region:boundary_seas"));
    }

    @Test
    void openSeaIsNotNamed() {
        NameBook book = new NameBook();
        assertEquals("", book.claim("water:9", draws("")).name());
        assertEquals(0, book.size());
        assertEquals(Map.of(), book.entries());
    }
}
