package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ShelvingTest {
    private static final int COPIES = 4;
    private static final int PLACES = 52;
    private static final int PER_PILE = 4;

    private static List<List<Integer>> deal(int titles, long seed) {
        return Shelving.deal(titles, COPIES, PLACES, PER_PILE, 5, seed);
    }

    @Test
    void everyCopyIsShelvedWhateverTheSeed() {
        for (int titles : new int[]{0, 1, 31, Shelving.room(COPIES, PLACES, PER_PILE)}) {
            for (long seed = 0; seed < 50; seed++) {
                List<List<Integer>> piles = deal(titles, seed);
                assertEquals(PLACES, piles.size());
                assertTrue(piles.stream().allMatch(p -> p.size() <= PER_PILE));
                for (int t = 0; t < titles; t++) {
                    int title = t;
                    assertEquals(COPIES, piles.stream().flatMap(List::stream).filter(i -> i == title).count(),
                            "title " + t + " of " + titles + ", seed " + seed);
                }
            }
        }
    }

    @Test
    void titlesPastTheRoomAreLeftOff() {
        int room = Shelving.room(COPIES, PLACES, PER_PILE);
        Set<Integer> shelved = deal(room + 3, 7).stream().flatMap(List::stream).collect(Collectors.toSet());
        assertEquals(room, shelved.size());
        assertTrue(shelved.stream().allMatch(t -> t < room));
    }

    @Test
    void theShelvesAreUnevenAndMixed() {
        for (long seed = 0; seed < 50; seed++) {
            List<List<Integer>> piles = deal(31, seed);
            Set<Integer> sizes = piles.stream().map(List::size).collect(Collectors.toSet());
            assertTrue(sizes.size() >= 4, "only pile sizes " + sizes + ", seed " + seed);
            long doubled = piles.stream().filter(p -> new HashSet<>(p).size() < p.size()).count();
            assertTrue(doubled <= 2, doubled + " piles hold a title twice, seed " + seed);
        }
    }

    @Test
    void theSameSeedDealsTheSameShelves() {
        assertEquals(deal(31, 11), deal(31, 11));
        assertNotEquals(deal(31, 11), deal(31, 12));
    }
}
