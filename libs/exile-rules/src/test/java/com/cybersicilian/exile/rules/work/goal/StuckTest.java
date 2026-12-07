package com.cybersicilian.exile.rules.work.goal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class StuckTest {
    @Test
    void progressKeepsTheWalkerGoing() {
        Stuck s = new Stuck(20);
        for (int t = 0; t < 100; t++) assertEquals(Stuck.Step.GOING, s.travel(t, 100 - t));
    }

    @Test
    void noProgressRepathsThenHopsThenGivesUp() {
        Stuck s = new Stuck(20);
        assertEquals(Stuck.Step.GOING, s.travel(0, 10));
        assertEquals(Stuck.Step.GOING, s.travel(19, 10));
        assertEquals(Stuck.Step.REPATH, s.travel(20, 10));
        assertEquals(Stuck.Step.HOP, s.travel(40, 10));
        assertEquals(Stuck.Step.GIVE_UP, s.travel(60, 10));
        s.reset();
        assertEquals(Stuck.Step.GOING, s.travel(61, 10));
    }

    @Test
    void shufflingInPlaceIsNoProgress() {
        Stuck s = new Stuck(10);
        s.travel(0, 10);
        s.travel(5, 9.8);
        assertEquals(Stuck.Step.REPATH, s.travel(10, 9.9));
    }

    @Test
    void strikesRestAGoalThatFailsTooOften() {
        Strikes k = new Strikes(100, 2);
        assertFalse(k.strike(0));
        assertFalse(k.strike(10));
        assertTrue(k.strike(20));
        assertFalse(k.strike(200), "a new window starts over");
    }

    @Test
    void toolsRankBestFirst() {
        ToolCategory axe = new ToolCategory("axe", List.of(new ToolCategory.Entry("#exile:axes/bronze", 20),
                new ToolCategory.Entry("#exile:axes/flint", 10), new ToolCategory.Entry("#exile:axes/stone", 10)));
        assertArrayEquals(new int[] {20, 10}, axe.ranksBestFirst());
        assertEquals(2, axe.at(10).size());
        assertEquals(20, axe.rank(m -> m.endsWith("bronze") || m.endsWith("flint")).getAsInt());
        assertTrue(axe.rank(m -> false).isEmpty());
    }
}
