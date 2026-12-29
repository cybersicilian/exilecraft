package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicLong;

class CatalogueFrameTest {
    @Test void searchAndDrawingShareOnlyTheProgressiveBudget() {
        var now = new AtomicLong();
        var frame = new CatalogueFrame(now::get);
        frame.step(1_000_000, until -> { assertEquals(1_000_000L, until); now.set(750_000); return null; });
        now.addAndGet(9_000_000); // unrelated drawing
        frame.step(4_000_000, until -> {
            assertEquals(3_250_000L, until - now.get());
            now.set(until);
            return null;
        });
        assertFalse(frame.open());
    }

    @Test void overrunDefersLaterStagesAndResetsNextFrame() {
        var now = new AtomicLong();
        var frame = new CatalogueFrame(now::get);
        frame.step(500_000, until -> now.addAndGet(6_000_000));
        assertFalse(frame.open());
        assertEquals(now.get(), frame.step(500_000, until -> until).longValue());
        assertTrue(new CatalogueFrame(now::get).open());
    }
}
