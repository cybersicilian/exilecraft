package com.cybersicilian.exile_commons.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class WorkshopStoresTest {
    @Test void aPartialSurveyNeverInventsSpentMaterials() {
        StoreCount shelves = new StoreCount();
        shelves.opening(Set.of(1L), false, Map.of("iron", 10L), Map.of("iron", 12.0));
        var before = shelves.beforeWork(Map.of("iron", 12.0), good -> true);
        shelves.afterWork(before, Map.of("iron", 1.0));
        assertEquals(10, shelves.available("iron", 10));
        assertEquals(0, shelves.collect(64, (g, n) -> fail()));
    }

    @Test void consumeWorkshopStockThenDebitOnlyOnceAcrossDawnsAndReloads() {
        StoreCount shelves = new StoreCount();
        var held = Map.of("iron", 10L, "wool", 4L);
        shelves.opening(Set.of(1L), true, held, Map.of("iron", 15.0, "wool", 4.0));
        var before = shelves.beforeWork(Map.of("iron", 15.0, "wool", 4.0), "iron"::equals);
        shelves.afterWork(before, Map.of("iron", 11.0, "wool", 2.0));
        assertEquals(10, shelves.available("iron", 10));
        assertEquals(4, shelves.available("wool", 4));
        before = shelves.beforeWork(Map.of("iron", 11.0), "iron"::equals);
        shelves.afterWork(before, Map.of("iron", 7.75));
        assertEquals(7, shelves.available("iron", 10));
        before = shelves.beforeWork(Map.of("iron", 7.75), "iron"::equals);
        shelves.afterWork(before, Map.of("iron", 6.25));
        assertEquals(6, shelves.available("iron", 10));
        CompoundTag saved = new CompoundTag();
        shelves.write(saved);
        StoreCount restored = new StoreCount();
        restored.read(saved);
        assertTrue(restored.reconcile(held).isEmpty());
        assertEquals(6, restored.available("iron", 10));
        assertEquals(0, restored.collect(64, (g, n) -> 0));
        assertEquals(2, restored.collect(2, (g, n) -> { restored.moved(g, -n); return n; }));
        assertEquals(6, restored.available("iron", 8));
        assertEquals(2, restored.collect(64, (g, n) -> { restored.moved(g, -n); return n; }));
        assertEquals(0, restored.collect(64, (g, n) -> fail()));
        assertTrue(restored.reconcile(Map.of("iron", 6L, "wool", 4L)).isEmpty());
    }

    @Test void aShortShelfDoesNotChargeForTheSameUseTwice() {
        var shelves = new StoreCount();
        shelves.opening(Set.of(1L), true, Map.of("timber", 4L), Map.of("timber", 4.0));
        shelves.afterWork(shelves.beforeWork(Map.of("timber", 4.0), good -> true), Map.of("timber", 2.0));
        assertEquals(Map.of("timber", 1L), shelves.reconcile(Map.of("timber", 1L)));
        assertEquals(0, shelves.collect(64, (g, n) -> fail()));
    }
}
