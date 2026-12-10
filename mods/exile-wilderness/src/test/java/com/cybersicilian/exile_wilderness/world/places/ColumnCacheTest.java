package com.cybersicilian.exile_wilderness.world.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** The column memo keeps its working set when the survey outgrows it, rather than dropping every tile (#2479). */
class ColumnCacheTest {
    private static int value(int x, int z) {
        return x * 31 + z;
    }

    @Test
    void answersAreTheFunctions() {
        ColumnCache cache = new ColumnCache(4, ColumnCacheTest::value);
        for (int x = -200; x < 200; x += 7) {
            for (int z = -200; z < 200; z += 11) {
                assertEquals(value(x, z), cache.at(x, z));
                assertEquals(value(x, z), cache.at(x, z));
            }
        }
    }

    @Test
    void aTileInUseOutlivesTheTurnover() {
        AtomicInteger reads = new AtomicInteger();
        ColumnCache cache = new ColumnCache(8, (x, z) -> {
            reads.incrementAndGet();
            return value(x, z);
        });
        cache.at(0, 0);
        for (int t = 1; t <= 40; t++) { // far more tiles than held, the home tile asked between each
            cache.at(t * 32, 0);
            cache.at(0, 0);
        }
        assertEquals(41, reads.get(), "the home column is read once, however many tiles came and went");
    }

    @Test
    void heldTilesStayBounded() {
        AtomicInteger reads = new AtomicInteger();
        ColumnCache cache = new ColumnCache(8, (x, z) -> {
            reads.incrementAndGet();
            return value(x, z);
        });
        for (int t = 0; t < 100; t++) {
            cache.at(t * 32, 0);
        }
        int before = reads.get();
        cache.at(0, 0); // long gone
        assertTrue(reads.get() > before, "an old tile is dropped once enough new ones came");
    }

    @Test
    void quartsKeepTheirWorkingSetToo() {
        AtomicInteger reads = new AtomicInteger();
        QuartCache cache = new QuartCache(8, (qx, qz) -> {
            reads.incrementAndGet();
            return Math.floorMod(qx + qz, 200);
        });
        cache.at(0, 0);
        for (int t = 1; t <= 40; t++) {
            assertEquals(Math.floorMod(t * 64, 200), cache.at(t * 64, 0));
            cache.at(0, 0);
        }
        assertEquals(41, reads.get());
    }
}
