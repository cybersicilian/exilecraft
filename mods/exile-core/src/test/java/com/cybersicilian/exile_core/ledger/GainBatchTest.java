package com.cybersicilian.exile_core.ledger;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.UUID;

class GainBatchTest {
    private static Ledger.Gain gain(String name, long n, float fraction, boolean held, boolean level) {
        return new Ledger.Gain(name, "test", n, level ? 3 : 2, fraction, 1, level, held);
    }

    @Test void repeatedAndInterleavedGainsKeepTotalsAndLatestProgress() {
        var batch = new GainBatch(UUID.randomUUID());
        var sent = new ArrayList<Ledger.Gain>();
        for (int i = 1; i <= 256; i++) {
            batch.add(gain("building", 3, i / 512f, false, false), sent::add);
            batch.add(gain("social", 1, i / 1024f, false, false), sent::add);
        }
        assertTrue(sent.isEmpty());
        batch.flush(sent::add);
        batch.flush(sent::add);
        assertEquals(java.util.List.of(gain("building", 768, .5f, false, false),
                gain("social", 256, .25f, false, false)), sent);
    }

    @Test void heldXpAndEachLevelBannerStaySeparate() {
        var batch = new GainBatch(UUID.randomUUID());
        var sent = new ArrayList<Ledger.Gain>();
        var input = java.util.List.of(gain("a", 8, .7f, false, false), gain("a", 3, .7f, true, false),
                gain("a", 9, 0, false, true), gain("b", 2, 0, false, true));
        input.forEach(row -> batch.add(row, sent::add));
        assertEquals(input, sent);
    }

    @Test void totalsNeverWrapOnTheWire() {
        var batch = new GainBatch(UUID.randomUUID());
        var sent = new ArrayList<Ledger.Gain>();
        batch.add(gain("a", Long.MAX_VALUE, 0, true, false), sent::add);
        batch.add(gain("a", 1, 0, true, false), sent::add);
        batch.flush(sent::add);
        assertEquals(2, sent.size());
        assertEquals(Long.MAX_VALUE, sent.getFirst().amount());
    }
}
