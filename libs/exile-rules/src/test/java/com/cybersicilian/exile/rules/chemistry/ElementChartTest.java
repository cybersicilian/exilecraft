package com.cybersicilian.exile.rules.chemistry;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.alchemy.AlchemyFog;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.chemistry.ElementChart.Element;
import com.cybersicilian.exile.rules.chemistry.ElementChart.Square;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ElementChartTest {
    static final ElementChart CHART = new ElementChart(List.of(
            new Element("Cu", false, "verdigris"),
            new Element("Na", false, null),
            new Element("K", false, "potash"),
            new Element("Rs", true, null)));
    static final Map<String, Vec2> LANDINGS = Map.of("verdigris", new Vec2(0.5, 0), "potash", new Vec2(2.5, 0.3));

    @Test
    void firstIsolationFillsTheSquareOnce() {
        Progress p = new Progress();
        assertEquals(Square.EMPTY, CHART.square(p, "Cu"));
        assertTrue(CHART.isolate(p, "Cu"), "the first copper ingot isolates copper");
        assertEquals(Square.FILLED, CHART.square(p, "Cu"));
        assertFalse(CHART.isolate(p, "Cu"), "a second copper ingot pays nothing");
        assertFalse(CHART.isolate(p, "Zz"), "an element off the Chart never fills");
        assertEquals(List.of("Cu"), CHART.isolatedSymbols(p));
    }

    @Test
    void theFlameNamesARealElementAndIsNewOnlyOnce() {
        Progress p = new Progress();
        ElementChart.Flame f = CHART.flame(p, "Na").orElseThrow();
        assertTrue(f.named());
        assertTrue(f.first());
        assertFalse(CHART.flame(p, "Na").orElseThrow().first());
        assertEquals(Square.EMPTY, CHART.square(p, "Na"), "naming by flame is not isolating");
        assertTrue(CHART.flame(p, "Xx").isEmpty());
    }

    @Test
    void starglassGlimpsesResoniumAsAQuestionMarkUntilIsolated() {
        Progress p = new Progress();
        ElementChart.Flame f = CHART.flame(p, "Rs").orElseThrow();
        assertFalse(f.named(), "no Chart element explains this flame");
        assertTrue(f.first());
        assertEquals(Square.GLIMPSED, CHART.square(p, "Rs"));
        assertEquals(List.of("Rs"), CHART.glimpsedSymbols(p));
        assertFalse(CHART.flame(p, "Rs").orElseThrow().first(), "a second glimpse pays nothing");
        assertTrue(CHART.isolate(p, "Rs"), "isolated at Act 3");
        assertEquals(Square.FILLED, CHART.square(p, "Rs"));
        assertTrue(CHART.glimpsedSymbols(p).isEmpty());
        ElementChart.Flame named = CHART.flame(p, "Rs").orElseThrow();
        assertTrue(named.named() && named.first(), "once isolated, the flame names it");
    }

    @Test
    void realElementsNeverShowAQuestionMark() {
        Progress p = new Progress();
        p.first(ElementChart.GLIMPSED + "Cu");
        assertEquals(Square.EMPTY, CHART.square(p, "Cu"));
    }

    @Test
    void fogClearsAroundEachIsolatedSaltsLanding() {
        Progress p = new Progress();
        assertTrue(CHART.fogPatches(p, LANDINGS::get).isEmpty());
        CHART.isolate(p, "K");
        CHART.isolate(p, "Na");   // a turning salt: no landing, no patch
        List<Vec2> patches = CHART.fogPatches(p, LANDINGS::get);
        assertEquals(List.of(new Vec2(2.5, 0.3)), patches);

        AlchemyMap water = new AlchemyMap("water", "water", 10, 10, List.of(), List.of(), List.of());
        Vec2 nearPotash = new Vec2(3.5, 0.5);
        assertFalse(AlchemyFog.visible(water, nearPotash, 1, Set.of()), "ring 2 is fogged at Alchemy 1");
        assertTrue(AlchemyFog.visible(water, nearPotash, 1, Set.of(), patches, 2.5), "potash's patch clears it");
        assertFalse(AlchemyFog.visible(water, new Vec2(-4, 0), 1, Set.of(), patches, 2.5), "the rest stays fogged");
        assertFalse(AlchemyFog.visible(water, new Vec2(0.5, 0.5), 0, Set.of(), List.of(), 2.5), "no patch, no level: fog");
    }

    @Test
    void duplicateSymbolsAreRefused() {
        assertThrows(IllegalArgumentException.class, () ->
                new ElementChart(List.of(new Element("Cu", false, null), new Element("Cu", false, null))));
    }
}
