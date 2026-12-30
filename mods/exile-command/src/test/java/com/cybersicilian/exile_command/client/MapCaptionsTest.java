package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class MapCaptionsTest {
    @Test void twoPitsAndAStandAtTheSameScreenPosition() {
        var layout = new MapCaptions(1067, 660);
        layout.reserve(591, 31, 466, 228);
        var first = layout.at(490, 495, 132, 16).orElseThrow();
        var second = layout.at(514, 497, 80, 16).orElseThrow();
        var third = layout.at(490, 494, 118, 16).orElseThrow();
        assertEquals(495, first.mid());
        assertFalse(first.hits(second) || second.hits(third) || third.hits(first));
        assertTrue(layout.at(625, 70, 92, 16).isEmpty());
    }

    @Test void exposeTheFullNameBesideEitherTableWhenTheAnchorIsStillVisible() {
        var layout = new MapCaptions(800, 480);
        layout.reserve(410, 30, 378, 310);
        layout.reserve(4, 40, 150, 280);
        var east = layout.at(402, 85, 120, 16).orElseThrow();
        var west = layout.at(160, 110, 120, 16).orElseThrow();
        assertTrue(east.contains(402, 85) && east.x() + east.w() <= 408);
        assertTrue(west.contains(160, 110) && west.x() >= 156);
        assertTrue(layout.at(440, 85, 40, 16).isEmpty());
    }

    @Test void denseNamesNeverCoverControlsOrEachOther() {
        for (int width = 320; width <= 1920; width += 8) {
            int height = width * 9 / 16;
            var grid = TownGrid.fit(width);
            var layout = new MapCaptions(width, height);
            var book = new MapCaptions.Bounds(grid.left(width), 31, grid.outer(), height / 2);
            layout.reserve(book.x(), book.y(), book.w(), book.h());
            layout.reserve(0, 0, width, 31);
            layout.reserve(0, height - 23, width, 23);
            assertTrue(layout.at(-1, 98, 30, 16).isEmpty());
            assertTrue(layout.at(width, 120, 30, 16).isEmpty());
            assertTrue(layout.at(90, 65, width + 1, 16).isEmpty());
            var shown = new ArrayList<MapCaptions.Bounds>();
            for (int i = 0; i < 60; i++) {
                int left = i * 79 % width, top = height * 3 / 4 + (i % 5) * 3;
                for (var b : layout.at(left, top, 67 + i, 16).stream().toList()) {
                    assertTrue(b.x() >= 2 && b.x() + b.w() <= width - 2 && b.y() >= 33 && b.y() + b.h() <= height - 25);
                    assertFalse(b.hits(book) || shown.stream().anyMatch(b::hits));
                    shown.add(b);
                }
            }
            assertFalse(shown.isEmpty());
        }
    }
}
