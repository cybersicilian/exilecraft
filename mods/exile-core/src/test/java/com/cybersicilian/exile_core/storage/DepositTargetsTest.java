package com.cybersicilian.exile_core.storage;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;

class DepositTargetsTest {
    @Test void quickStackReusesDiscoveryAndReadsLiveCapacity() {
        var revision = new AtomicInteger();
        var scans = new AtomicInteger();
        var space = new AtomicInteger(13);
        var targets = new DepositTargets<>(() -> { scans.incrementAndGet(); return space; }, revision::get);
        int moved = 0;
        for (int i = 0; i < 27; i++) if (targets.get().get() > 0) {
            targets.get().decrementAndGet();
            moved++;
        }
        assertEquals(13, moved);
        assertEquals(1, scans.get());
        revision.incrementAndGet();
        targets.get();
        assertEquals(2, scans.get());
        targets.invalidate();
        targets.get();
        assertEquals(3, scans.get());
    }
}
