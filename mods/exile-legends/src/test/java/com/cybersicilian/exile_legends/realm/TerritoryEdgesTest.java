package com.cybersicilian.exile_legends.realm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TerritoryEdgesTest {
    @Test
    void northAndWestSeamsBelongToExactlyOneTile() {
        TerritoryEdges.RegionAt<String> cell = (x, z) -> x < -16 || z < 0 ? "outer" : "inner";
        var edges = TerritoryEdges.trace(-16, 0, cell, k -> k);
        assertEquals(32, edges.size());
        for (int n = 0; n < 16; n++) {
            assertTrue(edges.contains(new TerritoryEdges.Edge(n * 16, "inner", "outer")));
            assertTrue(edges.contains(new TerritoryEdges.Edge(n | 256, "inner", "outer")));
        }
        assertTrue(TerritoryEdges.trace(-32, 0, cell, k -> k).isEmpty());
        assertTrue(TerritoryEdges.trace(-16, -16, cell, k -> k).isEmpty());
    }

    @Test
    void ownershipChangesWithoutRetracingAOneBlockEnclave() {
        TerritoryEdges.RegionAt<String> cell = (x, z) -> x == 3 && z == 2 ? "a" : "b";
        var edges = TerritoryEdges.trace(0, 0, cell, k -> k);
        int[] inside = {35, 291, 36, 307};
        int[] frontier = {547, 803, 548, 819};
        assertArrayEquals(inside, TerritoryEdges.encode(edges, Map.of()));
        assertArrayEquals(inside, TerritoryEdges.encode(edges, Map.of("a", 200, "b", 200)));
        assertArrayEquals(frontier, TerritoryEdges.encode(edges, Map.of("a", 200)));
        assertArrayEquals(frontier, TerritoryEdges.encode(edges, Map.of("a", 200, "b", 201)));
    }
}
