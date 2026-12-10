package com.cybersicilian.exile.rules.survey;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MapSheetsTest {
    static final int SAND = 2, WATER = 12, GRASS = 1;

    static byte px(int colour, int shade) {
        return (byte) (colour << 2 | shade);
    }

    @Test
    void theOutlinesOwnInksAndWaterAndBlankAreNotFiner() {
        assertFalse(MapSheets.finer(px(SAND, MapSheets.NORMAL), SAND, WATER));
        assertFalse(MapSheets.finer(px(SAND, MapSheets.LOWEST), SAND, WATER));
        assertFalse(MapSheets.finer(px(WATER, 2), SAND, WATER));
        assertFalse(MapSheets.finer((byte) 0, SAND, WATER));
        assertTrue(MapSheets.finer(px(SAND, 2), SAND, WATER), "relief-shaded sand is terrain work");
        assertTrue(MapSheets.finer(px(GRASS, MapSheets.NORMAL), SAND, WATER));
    }

    @Test
    void aMergeKeepsTheFinerPixelThenTheDrawnOne() {
        byte terrain = px(GRASS, 2), outline = px(SAND, MapSheets.NORMAL), water = px(WATER, 1);
        assertEquals(terrain, MapSheets.merge(outline, terrain, SAND, WATER));
        assertEquals(terrain, MapSheets.merge(terrain, outline, SAND, WATER));
        assertEquals(outline, MapSheets.merge((byte) 0, outline, SAND, WATER));
        assertEquals(water, MapSheets.merge(water, (byte) 0, SAND, WATER));
        assertEquals(0, MapSheets.merge((byte) 0, (byte) 0, SAND, WATER));
        byte other = px(GRASS, 0);
        assertEquals(terrain, MapSheets.merge(terrain, other, SAND, WATER), "both finer: the first sheet's");
    }

    @Test
    void twoHalfDrawnSheetsMakeOneWhole() {
        byte[] west = new byte[4], east = new byte[4];
        west[0] = px(GRASS, 1);
        west[1] = px(SAND, MapSheets.NORMAL);
        east[1] = px(GRASS, 2);
        east[2] = px(SAND, MapSheets.LOWEST);
        byte[] whole = MapSheets.merge(west, east, SAND, WATER);
        assertArrayEquals(new byte[] {px(GRASS, 1), px(GRASS, 2), px(SAND, MapSheets.LOWEST), 0}, whole);
        assertEquals(0, west[2], "the sheets are left as they were");
    }
}
