package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile_command.client.CommandStrip.Tool.*;

import com.cybersicilian.exile_command.client.CommandStrip.Tool;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class CommandStripTest {
    @Test void visibleToolsAndPointerHitsAgreeAtEveryScale() {
        for (int w = 320; w <= 1280; w++) for (int mode = 0; mode < 2; mode++) {
            var strip = CommandStrip.fit(w, mode == 0);
            var seen = EnumSet.noneOf(Tool.class);
            assertTrue(strip.width() + 2 * CommandStrip.LEFT <= w);
            int x = CommandStrip.LEFT + CommandStrip.PAD;
            assertNull(strip.at(x - 0.01));
            for (var tool : strip.tools()) {
                assertTrue(seen.add(tool));
                assertTrue(strip.span(tool) >= 14);
                assertSame(tool, strip.at(x));
                x += strip.span(tool);
                assertSame(tool, strip.at(x - 0.01));
            }
            assertNull(strip.at(x));
            assertEquals(x + CommandStrip.PAD, strip.width() + CommandStrip.LEFT);
            assertTrue(seen.containsAll(EnumSet.of(ZONES, WORKERS, JOBS, WORKS, BUILD, PAINT)));
            for (var restricted : EnumSet.of(TRADE, TOOL, WEAK, WALLS, WATCH)) {
                assertEquals(mode != 0, seen.contains(restricted));
            }
        }
    }

    @Test void tabHeightsAndReturnLinksLeaveRoomForOneFullTask() {
        for (int w = 320; w <= 890; w++) {
            var grid = TownGrid.fit(w);
            for (int h = 180; h < 230; h++) {
                int bottom = TownGrid.TOP + TownGrid.HEAD + grid.tabHeight(h) + 2 * TownGrid.PAD
                        + 4 + 2 * TownGrid.ROW + TownGrid.DETAILS;
                assertTrue(bottom <= h - TableWindow.STRIP);
            }
            for (var head : new TownGrid[]{grid, new TownGrid(grid.width() - TownGrid.HEAD)}) {
                for (int i = 0; i < 6; i++) {
                    assertTrue(head.metric(i + 1) - head.metric(i) >= 39);
                    assertEquals(i, head.metricAt(head.metric(i)));
                    assertEquals(i, head.metricAt(head.metric(i + 1) - 1));
                }
                assertEquals(-1, head.metricAt(-1));
                assertEquals(-1, head.metricAt(head.width()));
            }
        }
    }

    @Test void returnsUnwindOnlyContextualLinksAndPreserveEachTable() {
        var trail = new TableTrail<>(Tool.class);
        trail.remember(GOODS, 12);
        trail.link(GOODS, JOBS);
        trail.remember(JOBS, 5);
        trail.link(JOBS, WORKERS);
        trail.link(WORKERS, JOBS);
        assertEquals(GOODS, trail.previous());
        assertEquals(5, trail.position(JOBS));
        assertEquals(GOODS, trail.back());
        assertEquals(12, trail.position(GOODS));
        assertNull(trail.back());
        trail.link(WORKS, CAMP);
        trail.link(CAMP, ZONES);
        trail.link(ZONES, ZONES);
        assertEquals(CAMP, trail.back());
        assertEquals(WORKS, trail.back());
        trail.link(WORKS, CAMP);
        trail.clear();
        assertNull(trail.previous());
        assertEquals(12, trail.position(GOODS));
    }

    @Test void compactRosterShowsTheEntireFoundingCrewWithoutBlockingCommands() {
        for (int height = 180; height <= 520; height++) {
            var grid = TownGrid.fit(height * 16 / 9);
            for (int n : new int[] {1, 2, 3, 4, 9, 48}) {
                int details = grid.workerDetails(height, n);
                int fixed = grid.fixed(height) + details;
                var window = TableWindow.aboveTools(n, height, fixed, TownGrid.ROW, 16);
                assertTrue(window.rows() >= Math.min(n, 4));
                assertTrue(fixed + window.rows() * TownGrid.ROW <= height - TableWindow.STRIP - 2);
                assertTrue(TownGrid.ledgerTop(height) >= 12);
                if (height >= 242 || n == 1) assertEquals(TownGrid.DETAILS, details);
            }
        }
    }

    @Test void needsAndWorkUseTheSameSpaceWithNoPhantomWorkTargets() {
        for (int width = 298; width <= 458; width++) {
            var grid = new TownGrid(width);
            assertEquals(grid.duty(0), grid.need(0));
            assertEquals(grid.end(), grid.need(TownGrid.NEEDS));
            for (int i = 0; i < TownGrid.NEEDS; i++) {
                assertTrue(grid.need(i + 1) - grid.need(i) >= 23);
                for (int x = grid.need(i); x < grid.need(i + 1); x++) assertEquals(i, grid.needAt(x));
            }
            assertEquals(-1, grid.needAt(grid.mood()));
            assertEquals(-1, grid.needAt(grid.end()));
        }
    }
}
