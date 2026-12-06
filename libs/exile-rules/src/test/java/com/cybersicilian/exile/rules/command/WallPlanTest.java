package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WallPlanTest {
    private static void edgeToEdge(List<WallPlan.Column> line) {
        for (int i = 1; i < line.size(); i++) {
            WallPlan.Column a = line.get(i - 1), b = line.get(i);
            assertEquals(1, Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()), "each column shares an edge with the last: " + line);
        }
    }

    @Test
    void aStraightLineIsEveryColumnBetweenItsEnds() {
        List<WallPlan.Column> line = WallPlan.line(2, 5, 7, 5);
        assertEquals(6, line.size());
        assertEquals(new WallPlan.Column(2, 5), line.get(0));
        assertEquals(new WallPlan.Column(7, 5), line.get(5));
        edgeToEdge(line);
        assertEquals(List.of(new WallPlan.Column(3, 3)), WallPlan.line(3, 3, 3, 3), "a click plans one column");
    }

    @Test
    void aDiagonalLeavesNoCornerGap() {
        List<WallPlan.Column> line = WallPlan.line(0, 0, 5, 5);
        assertEquals(11, line.size(), "five steps each way, one at a time");
        edgeToEdge(line);
        assertEquals(new WallPlan.Column(5, 5), line.get(line.size() - 1));
        List<WallPlan.Column> back = WallPlan.line(4, -2, -3, 1);
        edgeToEdge(back);
        assertEquals(new WallPlan.Column(-3, 1), back.get(back.size() - 1));
    }

    @Test
    void aShallowLineKeepsCloseToTheStraightOne() {
        List<WallPlan.Column> line = WallPlan.line(0, 0, 10, 3);
        edgeToEdge(line);
        for (WallPlan.Column c : line) {
            double ideal = c.x() * 3 / 10.0;
            assertTrue(Math.abs(c.z() - ideal) <= 1.0, c + " strays from the line");
        }
    }

    @Test
    void aLongDragStopsAtTheLongestWall() {
        List<WallPlan.Column> line = WallPlan.line(0, 0, 200, 0);
        assertEquals(WallPlan.MAX_COLUMNS, line.size());
        assertEquals(new WallPlan.Column(WallPlan.MAX_COLUMNS - 1, 0), line.get(line.size() - 1));
    }

    @Test
    void heightsStayInTheirRangeAndCycle() {
        assertEquals(WallPlan.MIN_HEIGHT, WallPlan.height(0));
        assertEquals(WallPlan.MAX_HEIGHT, WallPlan.height(99));
        assertEquals(4, WallPlan.nextHeight(WallPlan.DEFAULT_HEIGHT));
        assertEquals(WallPlan.MIN_HEIGHT, WallPlan.nextHeight(WallPlan.MAX_HEIGHT));
    }
}
