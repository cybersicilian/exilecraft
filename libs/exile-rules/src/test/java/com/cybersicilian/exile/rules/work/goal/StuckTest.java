package com.cybersicilian.exile.rules.work.goal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class StuckTest {
    @Test void aSupplyWalkRepathsThenRefusesWithoutSkippingTheWalk() {
        var watch = new Stuck(20);
        assertEquals(Stuck.Step.GOING, watch.onFoot(0, 73));
        assertEquals(Stuck.Step.REPATH, watch.onFoot(20, 73));
        assertEquals(Stuck.Step.GOING, watch.onFoot(39, 73));
        assertEquals(Stuck.Step.GIVE_UP, watch.onFoot(40, 73));
        watch.reset();
        for (int t = 0; t <= 740; t++) assertEquals(Stuck.Step.GOING, watch.onFoot(42 + t, 74 - t / 10.0));
        watch.reset();
        assertEquals(Stuck.Step.GOING, watch.travel(900, 8));
        assertEquals(Stuck.Step.REPATH, watch.travel(920, 8));
        assertEquals(Stuck.Step.HOP, watch.travel(940, 8));
    }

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

    @Test
    void toolsRankByTierThenRankThenSpeed() {
        ToolCategory pick = new ToolCategory("pickaxe", List.of(new ToolCategory.Entry("#minecraft:pickaxes", 5)),
                List.of("minecraft:stone", "minecraft:iron_ore", "minecraft:diamond_ore", "minecraft:obsidian"));
        assertEquals(0, pick.tier(p -> false));
        assertEquals(3, pick.tier(p -> !p.equals("minecraft:obsidian")), "takes diamond ore, not obsidian: iron tier");
        assertEquals(4, pick.tier(p -> true));
        assertEquals("minecraft:stone", pick.speedProbe().orElseThrow());
        assertTrue(new ToolCategory.Score(3, 0, 1f).compareTo(new ToolCategory.Score(2, 10, 20f)) > 0, "tier first");
        assertTrue(new ToolCategory.Score(2, 10, 1f).compareTo(new ToolCategory.Score(2, 5, 20f)) > 0, "then rank");
        assertTrue(new ToolCategory.Score(2, 5, 8f).compareTo(new ToolCategory.Score(2, 5, 4f)) > 0, "then speed");
        assertEquals(0, new ToolCategory("axe", List.of()).tier(p -> true), "no probes, no tiers");
    }
}
