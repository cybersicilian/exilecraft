package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PatchInteriorTest {
    private static boolean[][] grid(String... rows) {
        boolean[][] g = new boolean[rows[0].length()][rows.length];
        for (int z = 0; z < rows.length; z++) {
            for (int x = 0; x < rows[z].length(); x++) g[x][z] = rows[z].charAt(x) == '#';
        }
        return g;
    }

    @Test
    void aSquarePatchIsDeepestAtItsCentre() {
        boolean[][] g = grid(
                ".......",
                ".#####.",
                ".#####.",
                ".#####.",
                ".#####.",
                ".#####.",
                ".......");
        PatchInterior.Cell c = PatchInterior.find(g, 1, 1).orElseThrow();
        assertEquals(3, c.x());
        assertEquals(3, c.z());
        assertEquals(3, c.depth());
    }

    @Test
    void theAnswerDoesNotDependOnWhereTheSearchStarts() {
        boolean[][] g = grid(
                "........",
                ".######.",
                ".######.",
                ".######.",
                ".######.",
                "........");
        PatchInterior.Cell a = PatchInterior.find(g, 1, 1).orElseThrow();
        PatchInterior.Cell b = PatchInterior.find(g, 6, 4).orElseThrow();
        assertEquals(a, b);
    }

    @Test
    void onlyThePatchConnectedToTheStartCounts() {
        boolean[][] g = grid(
                "#.#######",
                "..#######",
                "..#######",
                "..#######",
                "..#######");
        PatchInterior.Cell small = PatchInterior.find(g, 0, 0).orElseThrow();
        assertEquals(0, small.x());
        assertEquals(1, small.depth());
    }

    @Test
    void theGridEdgeCountsAsOutside() {
        boolean[][] g = grid(
                "#####",
                "#####",
                "#####",
                "#####",
                "#####");
        PatchInterior.Cell c = PatchInterior.find(g, 0, 0).orElseThrow();
        assertEquals(2, c.x());
        assertEquals(2, c.z());
        assertEquals(3, c.depth());
    }

    @Test
    void aStartOutsideThePatchFindsNothing() {
        boolean[][] g = grid("#.", "..");
        assertTrue(PatchInterior.find(g, 1, 1).isEmpty());
        assertTrue(PatchInterior.find(g, 5, 5).isEmpty());
    }
}
