package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** #3489: a diet is read in pieces that stop at a time, and another mod is asked only about what it may eat. */
class DietScanTest {
    static final List<Integer> THINGS = IntStream.range(0, 1000).boxed().toList();
    static final Predicate<Integer> EATS = i -> i % 7 == 0;
    static final Predicate<Integer> COMES_TO = i -> i % 100 == 3;

    static List<Integer> plain() {
        List<Integer> out = new ArrayList<>();
        for (int i : THINGS) if (EATS.test(i) || COMES_TO.test(i)) out.add(i);
        return out;
    }

    @Test
    void temptationsKeepTheirOrderAndStopAtTheFirstMatch() {
        List<Integer> calls = new ArrayList<>();
        var scan = new DietScan<>(List.of(1, 2, 3, 4), x -> x == 1, null, List.of(
                x -> { calls.add(x); return x == 2; },
                x -> { calls.add(-x); return x == 3; }));
        assertEquals(List.of(1, 2, 3), scan.finish());
        assertEquals(List.of(2, 3, -3, 4, -4), calls);
    }

    @Test
    void finishingAtOnceFindsEverythingInOrder() {
        DietScan<Integer> scan = new DietScan<>(THINGS, EATS, null, List.of(COMES_TO));
        assertEquals(plain(), scan.finish());
        assertTrue(scan.done());
        assertEquals(THINGS.size(), scan.asked());
    }

    @Test
    void aRunStopsAtItsTimeAndTheNextTakesItUp() {
        DietScan<Integer> scan = new DietScan<>(THINGS, EATS, null, List.of(COMES_TO));
        long[] now = {0};
        int runs = 0;
        // The clock is already past the time: each run tests one batch and no more.
        while (!scan.run(() -> now[0], 0)) {
            runs++;
            assertEquals((long) runs * DietScan.BATCH, scan.asked(), "one batch a run");
            assertFalse(scan.done());
        }
        assertEquals((THINGS.size() - 1) / DietScan.BATCH, runs);
        assertEquals(plain(), scan.liked(), "the same foods as a reading done at once");
    }

    @Test
    void aRunWithTimeLeftKeepsGoing() {
        DietScan<Integer> scan = new DietScan<>(THINGS, EATS, null, List.of());
        long[] now = {0};
        // Each look at the clock costs one unit; the time is five looks away.
        assertFalse(scan.run(() -> ++now[0], 5));
        assertEquals(5L * DietScan.BATCH, scan.asked());
        assertTrue(scan.run(() -> 0L, Long.MAX_VALUE));
        assertEquals(THINGS.stream().filter(EATS).toList(), scan.liked());
    }

    @Test
    void onlyWhatItMayEatIsAskedOfTheOtherMod() {
        Set<Integer> feeder = Set.of(0, 7, 14, 15, 700);
        List<Integer> askedOf = new ArrayList<>();
        Predicate<Integer> eats = i -> {
            askedOf.add(i);
            return EATS.test(i);
        };
        DietScan<Integer> scan = new DietScan<>(THINGS, eats, feeder::contains, List.of(COMES_TO));
        List<Integer> liked = scan.finish();
        assertEquals(List.of(0, 7, 14, 15, 700), askedOf, "asked once each, in order, and of nothing else");
        assertEquals(5, scan.asked());
        // 15 may be eaten but isn't; the things it comes to are still found among all of them.
        assertEquals(List.of(0, 3, 7, 14, 103, 203, 303, 403, 503, 603, 700, 703, 803, 903), liked);
    }

    @Test
    void aCreatureThatLikesNothingIsDoneWithoutAsking() {
        DietScan<Integer> scan = new DietScan<>(THINGS, null, null, List.of());
        assertTrue(scan.idle());
        assertTrue(scan.run(() -> 0L, 0));
        assertTrue(scan.liked().isEmpty());
        assertEquals(0, scan.asked());
    }

    @Test
    void aTestThatThrowsIsNotAskedAgain() {
        int[] calls = {0};
        Predicate<Integer> eats = i -> {
            calls[0]++;
            if (i == 40) throw new IllegalStateException("needs a living world");
            return EATS.test(i);
        };
        DietScan<Integer> scan = new DietScan<>(THINGS, eats, null, List.of());
        assertThrows(IllegalStateException.class, scan::finish);
        assertEquals(41, calls[0]);
        scan.finish();
        assertEquals(THINGS.size(), calls[0], "the scan goes on from the thing after");
        assertEquals(THINGS.stream().filter(i -> i != 40 && EATS.test(i)).toList(), scan.liked());
    }
}
