package com.cybersicilian.exile_wilderness.world.motif;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GlazeTest {
    @Test
    void wallsChooseTheGlass() {
        assertEquals(Glaze.CRUDE, Glaze.of("spruce_planks"));
        assertEquals(Glaze.CRUDE, Glaze.of("cobbled_deepslate"));
        assertEquals(Glaze.CRUDE, Glaze.of("mud_bricks"));
        assertEquals(Glaze.SQUARE, Glaze.of("mossy_stone_bricks"));
        assertEquals(Glaze.SMALL_DIAMOND, Glaze.of("deepslate_bricks"));
        assertEquals(Glaze.SMALL_DIAMOND, Glaze.of("polished_blackstone"));
        assertEquals(Glaze.LARGE_DIAMOND, Glaze.of("bricks"));
        assertEquals(Glaze.VERTICAL, Glaze.of("weathered_cut_copper"));
        assertEquals(Glaze.CRYSTAL, Glaze.of("smooth_quartz"));
        assertNull(Glaze.of("glass_pane"));
        assertNull(Glaze.of("lantern"));
    }

    @Test
    void onlyTallLightsInDressedStoneAreStained() {
        assertEquals("chipped:square_leaded_glass", Glaze.SQUARE.block(1, 3, 3, 7));
        assertEquals("chipped:square_leaded_glass", Glaze.SQUARE.block(8, 4, 32, 7));
        assertTrue(Glaze.SQUARE.block(2, 3, 6, -7).endsWith("_stained_glass"));
        assertEquals("exile_wilderness:crude_glass", Glaze.CRUDE.block(2, 4, 8, 7));
        assertEquals("exile_wilderness:crystal_glass", Glaze.CRYSTAL.block(2, 4, 8, 7));
    }
}
