package io.github.stainlessstasis.satiscraftory;

import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreRichness;
import io.github.stainlessstasis.satiscraftory.resource_scan.RichnessMap;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OreScanRulesTest {
    @Test
    void theCommonestKindIsMinedAndTiesGoByName() {
        assertEquals(new OreRichness.Dominant("iron", 40), OreRichness.dominant(Map.of("iron", 40, "coal", 12)));
        assertEquals("copper", OreRichness.dominant(Map.of("tin", 9, "copper", 9)).kind());
        assertNull(OreRichness.dominant(Map.of()).kind());
    }

    @Test
    void richnessSetsThePace() {
        assertFalse(OreRichness.minable(OreRichness.MIN_ORE - 1));
        assertEquals(0, OreRichness.intervalTicks(OreRichness.MIN_ORE - 1), "lean ground idles the miner");
        assertEquals(2, OreRichness.itemsPerMinute(6), 1e-9, "the leanest minable ground: 2 a minute");
        assertEquals(600, OreRichness.intervalTicks(6));
        assertEquals(15, OreRichness.itemsPerMinute(45), 1e-9, "ordinary iron ground");
        assertEquals(80, OreRichness.itemsPerMinute(240), 1e-9, "a deposit");
        assertEquals(OreRichness.MAX_ITEMS_PER_MINUTE, OreRichness.itemsPerMinute(10_000), 1e-9, "capped at Mk1 pure");
        assertEquals(10, OreRichness.intervalTicks(10_000));
    }

    @Test
    void richChunksStandOutFromTheirCountry() {
        int u = RichnessMap.UNKNOWN;
        int[] counts = {30, 28, 35, u, 0, 31, 200, 29, 64};
        assertEquals(31, RichnessMap.median(counts));
        assertEquals(62, RichnessMap.richThreshold(counts));
        assertEquals(List.of(6, 8), RichnessMap.richCells(counts, 24), "richest first");
        assertEquals(List.of(6), RichnessMap.richCells(counts, 1));
        int[] lean = {2, 3, 4, 5};
        assertTrue(RichnessMap.richCells(lean, 24).isEmpty(), "a rare ore's stray blocks are not a deposit (floor)");
    }

    @Test
    void shadesRunFromNoneToTheRichest() {
        assertEquals(RichnessMap.UNKNOWN, RichnessMap.shade(RichnessMap.UNKNOWN, 100));
        assertEquals(0, RichnessMap.shade(0, 100));
        assertEquals(1, RichnessMap.shade(1, 100));
        assertEquals(RichnessMap.SHADES - 1, RichnessMap.shade(100, 100));
    }

    @Test
    void aPresenceScanShowsWhereButNotHowMuch() {
        int u = RichnessMap.UNKNOWN;
        int[] raw = {30, 28, 35, u, 0, 31, 200, 29, 64};
        int[] seen = java.util.Arrays.stream(raw).map(RichnessMap::presence).toArray();
        assertArrayEquals(new int[] {1, 1, 1, u, 0, 1, 1, 1, 1}, seen);
        assertTrue(RichnessMap.richCells(seen, 24).isEmpty(), "no deposit stands out (#2370)");
        assertEquals(RichnessMap.shade(1, 1), RichnessMap.shade(seen[6], 1), "the deposit shades like its country");
    }
}
