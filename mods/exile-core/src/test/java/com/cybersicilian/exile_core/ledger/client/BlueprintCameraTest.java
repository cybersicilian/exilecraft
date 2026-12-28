package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BlueprintCameraTest {
    private static BlueprintCamera camera(int layers) {
        var c = new BlueprintCamera(layers);
        c.layout(320, 90, 266, 220);
        return c;
    }

    @Test
    void orbitCapturesOnlyTheModelAndStopsOnReleaseOrPageChange() {
        var c = camera(9);
        assertFalse(c.press(100, 200, 0));
        assertFalse(c.press(340, 80, 0));
        assertFalse(c.move(350, 230, 0));
        assertTrue(c.press(450, 200, 0));
        assertTrue(c.move(516.5, 222, 0));
        assertEquals(15f, c.yaw(), .001f);
        assertEquals(BlueprintCamera.ISO_TILT + 10, c.tilt(), .001f);
        assertTrue(c.move(620, 920, 0));
        assertEquals(89f, c.tilt());
        assertFalse(c.release(1));
        assertTrue(c.release(0));
        assertFalse(c.move(450, 200, 0));
        assertTrue(c.press(450, 200, 0));
        c.cancel();
        assertFalse(c.dragging());
        assertEquals(9, c.visible());
    }

    @Test
    void zoomKeepsThePointerFixedAndPanIsBounded() {
        var c = camera(7);
        assertFalse(c.scroll(50, 150, 1, false));
        assertEquals(1f, c.zoom());
        float dx = 500 - c.centerX(), dy = 230 - c.centerY();
        assertTrue(c.scroll(500, 230, 2.5, false));
        assertEquals(dx, (500 - c.centerX()) / c.zoom(), .001);
        assertEquals(dy, (230 - c.centerY()) / c.zoom(), .001);
        float before = c.centerX();
        assertTrue(c.press(440, 200, 1));
        assertTrue(c.move(450, 200, 1));
        assertEquals(before + 10, c.centerX(), .001);
        assertEquals(-45f, c.yaw());
        c.move(9000, 9000, 1);
        assertTrue(c.centerX() <= 453 + 133 * (c.zoom() - 1));
        c.release(1);
        c.scroll(450, 200, 100, false);
        assertEquals(8f, c.zoom());
        c.scroll(450, 200, -200, false);
        assertEquals(.5f, c.zoom());
        assertEquals(453f, c.centerX());
        assertEquals(200f, c.centerY());
    }

    @Test
    void scrubAndShiftWheelClampAtBothEndsAndResetRestoresTheRoof() {
        var c = camera(9);
        c.rotate(90);
        c.scroll(450, 150, 3, false);
        float zoom = c.zoom();
        assertTrue(c.scroll(450, 150, -1, true));
        assertEquals(8, c.visible());
        assertEquals(zoom, c.zoom());
        assertTrue(c.press((c.trackLeft() + c.trackRight()) / 2., c.trackY(), 0));
        assertEquals(5, c.visible());
        c.move(60, 60, 0);
        assertEquals(1, c.visible());
        c.step(-1);
        assertEquals(1, c.visible());
        c.move(700, 90, 0);
        assertEquals(9, c.visible());
        c.step(1);
        assertEquals(9, c.visible());
        c.step(-4);
        assertEquals(45f, c.yaw());
        c.reset();
        assertFalse(c.dragging());
        assertEquals(1f, c.zoom());
        assertEquals(-45f, c.yaw());
        assertEquals(9, c.visible());
        var single = camera(1);
        single.step(-1);
        assertEquals(1, single.visible());
        assertFalse(single.press(single.thumb(), single.trackY(), 0));
    }

    @Test
    void denseCutNeverShowsMaterialsFromAnUpperLayerOrFillsAnEmptyFootprint() {
        var layers = new ArrayList<List<String>>();
        for (String row : List.of("F", "R", " ", "C")) layers.add(Collections.nCopies(65, row.repeat(65)));
        var slices = new BlueprintSlices(layers, Set.of('F', 'R', 'C'));
        assertTrue(slices.simplified());
        for (int top = 1; top <= layers.size(); top++) {
            var cells = slices.below(top);
            assertFalse(cells.isEmpty());
            assertTrue(cells.size() <= 4096);
            for (var cell : cells) {
                assertTrue(cell.y() + cell.height() <= top);
                assertTrue(cell.x() + cell.width() <= 65 && cell.z() + cell.depth() <= 65);
                assertEquals(layers.get(cell.y() + cell.height() - 1).get(0).charAt(0), cell.symbol());
                if (top == 1) assertEquals('F', cell.symbol());
            }
        }
        assertTrue(slices.below(1).stream().allMatch(cell -> cell.symbol() == 'F'));
    }

    @Test
    void allLayerHeightsCanBeScrubbedOnTheSmallestJournalPage() {
        var c = camera(64);
        for (int i = 1; i <= 64; i++) {
            c.step(i - c.visible());
            int pixel = c.thumb();
            c.reset();
            assertTrue(c.press(pixel, c.trackY() + 11, 0));
            assertEquals(i, c.visible());
            c.release(0);
        }
    }

    @Test
    void sparseCutKeepsHolesAndRestoresOriginalCells() {
        var slices = new BlueprintSlices(List.of(List.of(" A "), List.of("   "), List.of("BBB")), Set.of('A', 'B'));
        assertFalse(slices.simplified());
        var full = slices.below(3);
        assertEquals(4, full.size());
        assertEquals(List.of(new BlueprintSlices.Cell(1, 0, 0, 1, 1, 1, 'A')), slices.below(2));
        assertEquals(full, slices.below(3));
    }
}
