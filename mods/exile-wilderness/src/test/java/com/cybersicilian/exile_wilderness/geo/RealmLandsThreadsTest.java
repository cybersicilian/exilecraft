package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/**
 * A seed's survey read on many threads is the survey read on one (RealmLands, RegionFeatures.prepare, WaterAhead):
 * the same lands in the same order, the same features, links and sites, and the rivers the biomes draw named alike.
 */
class RealmLandsThreadsTest {
    private static final long SEED = 2027L;
    private static final int REACH = 10_000;
    private static final int THREADS = 6;

    @Test
    void aSurveyOnManyThreadsIsTheSurveyOnOne() {
        Geography first = SeededWorld.of(SEED).geography;
        Geography second = SeededWorld.of(SEED).geography;
        long t0 = System.nanoTime();
        LandSurvey one = RealmLands.survey(first, REACH);
        long t1 = System.nanoTime();
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        AtomicLong found = new AtomicLong();
        AtomicLong heard = new AtomicLong();
        AtomicLong foundFirst = new AtomicLong(-1);
        Set<Thread> readers = ConcurrentHashMap.newKeySet();
        LandSurvey many;
        try {
            many = RealmLands.survey(second, REACH, pool, new RealmLands.Progress() {
                @Override
                public void found(int done, int total) {
                    found.accumulateAndGet((long) total << 32 | done, Math::max);
                }

                @Override
                public void read(int done, int total) {
                    foundFirst.compareAndSet(-1, found.get());
                    readers.add(Thread.currentThread());
                    heard.accumulateAndGet((long) total << 32 | done, Math::max);
                }
            });
        } finally {
            pool.shutdown();
        }
        long t2 = System.nanoTime();
        System.out.printf("Realm lands, seed %d: %d lands surveyed on one thread in %,d ms, on %d threads in %,d ms (%d read regions); %d rivers%n",
                SEED, one.lands().size(), (t1 - t0) / 1_000_000, THREADS, (t2 - t1) / 1_000_000, readers.size(),
                one.lands().stream().flatMap(l -> l.features().stream()).filter(f -> f.is(Feature.Kind.RIVER)).count());
        assertEquals(one.lands().size(), many.lands().size(), "lands");
        for (int i = 0; i < one.lands().size(); i++) {
            assertEquals(one.lands().get(i), many.lands().get(i), "land " + i);
        }
        assertEquals(one, many, "the whole survey");
        assertEquals(heard.get() >>> 32, heard.get() & 0xFFFFFFFFL, "the progress heard reaches every region read");
        assertTrue(found.get() >>> 32 > 0, "the sweep reports its places");
        assertEquals(found.get() >>> 32, foundFirst.get() & 0xFFFFFFFFL, "the sweep is whole before the first region is read");
        assertTrue(readers.size() > 1, "regions read on more than one thread: " + readers.size());
    }
}
