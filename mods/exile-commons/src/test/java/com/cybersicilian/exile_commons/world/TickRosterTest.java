package com.cybersicilian.exile_commons.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class TickRosterTest {
    @Test void sharedWithinOneTickAndInvalidatedByRosterChanges() {
        var index = new TickRoster<Object, Integer>();
        var builds = new AtomicInteger();
        var town = new Object();
        for (int i = 0; i < 200; i++) assertEquals(1, index.get(40, town, t -> builds.incrementAndGet()));
        assertEquals(2, index.get(40, new Object(), t -> builds.incrementAndGet()));
        index.clear();
        assertEquals(3, index.get(40, town, t -> builds.incrementAndGet()));
        assertEquals(4, index.get(41, town, t -> builds.incrementAndGet()));
    }
}
