package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SpoilageTest {
    @Test
    void stagesFollowAge() {
        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(0, 8));
        assertEquals(Spoilage.Stage.GOOD, Spoilage.stage(2, 8));
        assertEquals(Spoilage.Stage.STALE, Spoilage.stage(4, 8));
        assertEquals(Spoilage.Stage.SPOILING, Spoilage.stage(7, 8));
        assertEquals(Spoilage.Stage.ROTTEN, Spoilage.stage(8, 8));
        assertEquals(Spoilage.Stage.FRESH, Spoilage.stage(500, 0), "salt and grain never spoil");
    }

    @Test
    void mergingKeepsTheOlderBatch() {
        assertEquals(10, Spoilage.merge(10, 14));
        assertEquals(10, Spoilage.merge(14, 10));
    }

    @Test
    void mixedFluidsAverageTheirDaysByVolume() {
        assertEquals(15.0, Spoilage.mix(10, 250, 20, 250), 1e-9);
        assertEquals(12.5, Spoilage.mix(10, 750, 20, 250), 1e-9);
        assertEquals(10.0, Spoilage.mix(10, 1000, 10, 5), 1e-9, "one batch day stays put");
        assertEquals(10.0, Spoilage.mix(10, 0, 30, 0), 1e-9, "nothing poured keeps the older day");
        assertTrue(Spoilage.mix(10, 8000, 20, 5) > 10.0, "a trickle of fresh fluid still counts");
        assertEquals(12, Spoilage.pouredDay(12.99));
        assertEquals(-3, Spoilage.pouredDay(-2.5));
    }

    @Test
    void coldStorageMovesTheBatchDayLater() {
        assertEquals(103, Spoilage.leaveStorage(100, 4, Spoilage.Storage.ICEBOX));
        assertEquals(100, Spoilage.leaveStorage(100, 4, Spoilage.Storage.WARM));
        assertEquals(104, Spoilage.leaveStorage(100, 4, Spoilage.Storage.SEALED));
        assertEquals(98, Spoilage.leaveStorage(100, 4, Spoilage.Storage.HOT));
    }

    @Test
    void stacksThatWentInTogetherComeOutTogether() {
        long a = Spoilage.leaveStorage(50, 7, Spoilage.Storage.CELLAR);
        long b = Spoilage.leaveStorage(50, 7, Spoilage.Storage.CELLAR);
        assertEquals(a, b);
    }

    @Test
    void crocksAndJarsSlowTheRoomsRate() {
        assertEquals(0.5, Spoilage.rate(Spoilage.Storage.WARM, Spoilage.Container.CROCK), 1e-9);
        assertEquals(0.25, Spoilage.rate(Spoilage.Storage.CELLAR, Spoilage.Container.CROCK), 1e-9);
        assertEquals(1.0, Spoilage.rate(Spoilage.Storage.WARM, Spoilage.Container.OPEN), 1e-9);
        // eight days in a jar in a warm room ages food six
        assertEquals(102, Spoilage.leaveStorage(100, 8, Spoilage.rate(Spoilage.Storage.WARM, Spoilage.Container.STORAGE_JAR)));
        assertTrue(Spoilage.rate(Spoilage.Storage.WARM, Spoilage.Container.CROCK)
                < Spoilage.rate(Spoilage.Storage.WARM, Spoilage.Container.STORAGE_JAR), "a lidded crock keeps better than a jar");
    }
}
