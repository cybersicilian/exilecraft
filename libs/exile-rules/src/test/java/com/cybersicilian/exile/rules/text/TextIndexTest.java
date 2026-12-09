package com.cybersicilian.exile.rules.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class TextIndexTest {
    private static final List<String> ROWS = List.of("Iron Ore", "Raw Iron", "Ore Washer", "Émile's Pickaxe", "Oak Log");
    private static final TextIndex<String> INDEX = new TextIndex<>(ROWS, Function.identity());

    @Test
    void findsEveryWordInAnyOrderAndKeepsTheRowsOrder() {
        assertEquals(List.of("Iron Ore", "Raw Iron"), INDEX.find("iron"));
        assertEquals(List.of("Iron Ore"), INDEX.find("ore IRON"));
        assertEquals(List.of("Iron Ore", "Ore Washer"), INDEX.find("ore"));
    }

    @Test
    void accentsMatchEitherWay() {
        assertEquals(List.of("Émile's Pickaxe"), INDEX.find("emile"));
        assertEquals(List.of("Émile's Pickaxe"), INDEX.find("ÉMILE pick"));
    }

    @Test
    void anEmptySearchKeepsEveryRow() {
        assertEquals(ROWS, INDEX.find("  "));
        assertEquals(5, INDEX.size());
    }

    @Test
    void plainTextOnlyLowersAsciiAndStripsAccentsOtherwise() {
        assertEquals("oak log", Search.plain("Oak LOG"));
        assertEquals("emile", Search.plain("Émile"));
        assertTrue(Search.of("oak").findsPlain("oak log"));
    }
}
