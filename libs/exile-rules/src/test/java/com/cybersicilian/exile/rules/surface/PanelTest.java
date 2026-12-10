package com.cybersicilian.exile.rules.surface;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PanelTest {
    // A 1x1 face in the z=0 plane, top-left at (0,1,0), u along +x, v down (-y); viewed from +z.
    private static final double[] O = {0, 1, 0}, U = {1, 0, 0}, V = {0, -1, 0};
    private final Panel panel = new Panel(32, 32, 0.25, 0.25, 0.75, 0.75, List.of(
            new Widget.Gauge(0, 0, 32, 4, "heat", false),
            new Widget.Button(4, 8, 8, 8, "start", "Go"),
            new Widget.Dial(20, 8, 8, 8, "turn", 4)));

    @Test
    void aRayThroughAButtonPicksIt() {
        // panel pixel (8,12) -> u = .25 + 8/32*.5 = .375, v = .25 + 12/32*.5 = .4375
        var hit = panel.pick(O, U, V, new double[] {0.375, 1 - 0.4375, 2}, new double[] {0, 0, -1});
        assertEquals("start", hit.orElseThrow().id());
    }

    @Test
    void unpressableOutsideAndBackwardRaysPickNothing() {
        assertTrue(panel.pick(O, U, V, new double[] {0.5, 0.5, 2}, new double[] {0, 0, -1}).isEmpty()); // gap
        assertTrue(panel.pick(O, U, V, new double[] {0.375, 0.5, 2}, new double[] {0, 0, 1}).isEmpty()); // away
        assertTrue(panel.pick(O, U, V, new double[] {0.375, 0.5, 9}, new double[] {0, 0, -1}).isEmpty()); // too far
        assertTrue(panel.pick(O, U, V, new double[] {0.1, 0.9, 2}, new double[] {0, 0, -1}).isEmpty()); // off panel
    }

    @Test
    void stylesFollowTheActs() {
        assertSame(Style.CHALK, Style.forAct(0));
        assertSame(Style.PARCHMENT, Style.forAct(2));
        assertSame(Style.MECHANICAL, Style.forAct(4));
        assertSame(Style.AMBER, Style.forAct(7));
        assertSame(Style.AMBER, Style.forAct(99));
    }
}
