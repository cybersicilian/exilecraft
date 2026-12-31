package com.cybersicilian.exile_core.crafting;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssemblyStockTest {
    @Test void reserveTheOnlyExactChoice() {
        var parts = List.of("planks", "oak");
        var stock = List.of("oak", "birch");
        assertArrayEquals(new int[]{1, 0}, AssemblyStock.assign(parts, stock, s -> 1,
                (part, s) -> part.equals("planks") || part.equals(s)));
        assertEquals(0, AssemblyStock.assign(parts, List.of("oak"), s -> 1, (part, s) -> true).length);
    }

    @Test void exactFullBatch() {
        var parts = Collections.nCopies(36, "scale");
        var stock = List.of("scale", "other");
        assertEquals(36, AssemblyStock.assign(parts, stock, s -> 36, String::equals).length);
        assertEquals(0, AssemblyStock.assign(parts, stock, s -> 35, String::equals).length);
        assertEquals(0, AssemblyStock.assign(parts, stock, s -> 0, String::equals).length);
    }
}
