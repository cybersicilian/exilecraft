package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.town.Route;
import java.util.List;
import org.junit.jupiter.api.Test;

class RouteTest {
    @Test
    void aStraightRouteHasAPointEverySixBlocks() {
        Route r = Route.straight(0, 0, 60, 0);
        assertEquals(11, r.size());
        assertEquals(60, r.length(), 1e-9);
        assertArrayEquals(new double[] {30, 0}, r.at(0.5), 1e-9);
        assertEquals(0.25, r.fractionAt(15, 7), 1e-9, "a point off the road projects onto it");
        assertEquals(5, r.pointBefore(0.5));
    }

    @Test
    void aBendingRouteIsWalkedAlongItsBends() {
        Route r = Route.of(List.of(new int[] {0, 0}, new int[] {10, 0}, new int[] {10, 10}));
        assertEquals(20, r.length(), 1e-9);
        assertArrayEquals(new double[] {10, 5}, r.at(0.75), 1e-9);
        assertEquals(0.75, r.fractionAt(12, 5), 1e-9);
        Route back = r.reversed();
        assertArrayEquals(new double[] {10, 10}, back.at(0), 1e-9);
        assertTrue(back.startsNear(11, 11));
        assertFalse(r.startsNear(11, 11));
    }

    @Test
    void itSavesAsFlatPairs() {
        Route r = Route.of(List.of(new int[] {1, 2}, new int[] {3, 4}, new int[] {5, 6}));
        Route back = Route.fromFlat(r.flat());
        assertNotNull(back);
        assertEquals(3, back.size());
        assertEquals(5, back.x(2));
        assertEquals(6, back.z(2));
        assertNull(Route.fromFlat(new int[] {1, 2}));
    }
}
