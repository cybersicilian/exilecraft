package com.cybersicilian.exile_core.compat.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComparisonSlotTest {
    private static IllegalStateException missingBack() {
        return new IllegalStateException("Unable to get the slotType from slotReference or from converting the curios id to accessories! Id: back");
    }

    @Test void unresolvedBackDoesNotPreventLaterComparisons() {
        assertFalse(ComparisonSlot.accepts("back", () -> { throw missingBack(); }));
        assertTrue(ComparisonSlot.accepts("ring", () -> true));
        assertFalse(ComparisonSlot.accepts("ring", () -> false));
    }

    @Test void unrelatedFailuresAreVisible() {
        var failure = new IllegalStateException("inventory unavailable");
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> ComparisonSlot.accepts("back", () -> { throw failure; })));
        assertThrows(IllegalStateException.class, () -> ComparisonSlot.accepts("ring", () -> { throw missingBack(); }));
    }
}
