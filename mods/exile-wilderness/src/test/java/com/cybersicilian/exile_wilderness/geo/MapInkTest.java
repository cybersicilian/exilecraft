package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.MapInk.Shade;
import org.junit.jupiter.api.Test;

class MapInkTest {
    @Test
    void aContourIsOnePixelWideOnTheUpperSide() {
        // A slope rising one block per pixel eastward: the contour at 80 falls on the pixel at 80, not 79 or 81.
        int lines = 0;
        for (int h = 70; h < 90; h++) {
            if (MapInk.contour(h, h - 1, h, 16)) {
                lines++;
                assertEquals(80, h);
            }
        }
        assertEquals(1, lines);
        assertFalse(MapInk.contour(80, 81, 80, 16), "going down a contour is the lower side");
    }

    @Test
    void zoomedOutMapsSpaceTheirContours() {
        assertEquals(16, MapInk.interval(1));
        assertEquals(16, MapInk.interval(4));
        assertEquals(32, MapInk.interval(8));
        assertEquals(64, MapInk.interval(16));
    }

    @Test
    void slopesFacingTheNorthWestAreLit() {
        assertEquals(Shade.HIGH, MapInk.relief(70, 66, 66, 1, 0), "higher than west and north: faces the light");
        assertEquals(Shade.LOW, MapInk.relief(66, 70, 70, 1, 1), "lower than west and north: in shadow");
        assertEquals(Shade.NORMAL, MapInk.relief(64, 64, 64, 1, 0));
        assertEquals(Shade.NORMAL, MapInk.relief(66, 64, 68, 1, 0), "rising one way and falling the other is flat to the light");
    }

    @Test
    void ringBordersAreSolidAndRegionBordersDotted() {
        assertTrue(MapInk.border("a", "a", "a", 1, 2, 1, 1), "a ring edge inks every pixel");
        assertTrue(MapInk.border("a", "b", "a", 1, 1, 1, 0));
        assertFalse(MapInk.border("a", "b", "a", 1, 1, 1, 1), "a region edge skips every other pixel");
        assertFalse(MapInk.border("a", "a", "a", 1, 1, 1, 0));
    }

    @Test
    void inkWinsOverRelief() {
        assertEquals(Shade.LOWEST, MapInk.land(70, 66, 66, 1, 0, true));
        assertEquals(Shade.LOWEST, MapInk.land(64, 63, 64, 1, 0, false), "64 is a contour height");
        assertEquals(Shade.NORMAL, MapInk.land(70, 70, 70, 1, 0, false));
    }

    @Test
    void anOutlineDrawerLeavesFinerWork() {
        int sand = 2, water = 12, grass = 1;
        assertTrue(MapInk.finerThanOutline(grass, Shade.NORMAL, sand, water), "terrain colour is finer work");
        assertTrue(MapInk.finerThanOutline(sand, Shade.HIGH, sand, water), "a lit desert slope is finer work");
        assertFalse(MapInk.finerThanOutline(sand, Shade.NORMAL, sand, water), "the outline's own land");
        assertFalse(MapInk.finerThanOutline(sand, Shade.LOWEST, sand, water), "the outline's own ink");
        assertFalse(MapInk.finerThanOutline(0, Shade.LOW, sand, water), "blank is drawn over");
        assertFalse(MapInk.finerThanOutline(water, Shade.NORMAL, sand, water), "water is vanilla's");
    }
}
