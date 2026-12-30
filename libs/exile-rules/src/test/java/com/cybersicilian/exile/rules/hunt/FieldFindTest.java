package com.cybersicilian.exile.rules.hunt;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.hunt.FieldFind.Tier;
import java.util.List;
import org.junit.jupiter.api.Test;

class FieldFindTest {
    private static final List<Tier<String>> STOCK = List.of(new Tier<>(1, "zinc"), new Tier<>(3, "bronze"));

    @Test
    void roamingSpeciesUseTheLowerOfTwoDates() {
        var find = new FieldFind<>("iron", true, STOCK);
        assertTrue(find.pick(10, -1, 0).isEmpty());
        assertTrue(find.pick(0, 10, 0).isEmpty());
        assertTrue(find.pick(10, 0, 0).isEmpty());
        assertEquals("zinc", find.pick(2, 7, 0).orElseThrow());
        assertEquals("zinc", find.pick(7, 1, 0).orElseThrow());
        assertEquals("bronze", find.pick(3, 3, 0.2499).orElseThrow());
        assertTrue(find.pick(10, 10, 0.25).isEmpty());
    }

    @Test
    void regionalSalvageStillRequiresTheHunter() {
        var find = new FieldFind<>("copper", false, List.of(new Tier<>(10, "wire")));
        assertTrue(find.pick(9, 10, 0.1).isEmpty());
        assertEquals("wire", find.pick(10, -1, 0.1).orElseThrow());
    }

    @Test
    void rejectAnAmbiguousSchedule() {
        assertThrows(IllegalArgumentException.class, () -> new FieldFind<>("iron", true, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new FieldFind<>("zinc", true, STOCK));
        assertThrows(IllegalArgumentException.class, () -> new FieldFind<>("iron", true, STOCK.reversed()));
        assertThrows(IllegalArgumentException.class, () -> new FieldFind<>("iron", true, List.of(new Tier<>(11, "x"))));
    }
}
