package com.cybersicilian.exile.rules.recipes;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.text.Search;
import org.junit.jupiter.api.Test;

class QueryTest {
    private record Thing(String name, String mod, String tags, String tooltip) implements Query.Words {
        @Override public String identifier() { return "test:" + name.replace(' ', '_'); }
    }

    private static final Thing INGOT = thing("Bronze Ingot", "create Create", "c:ingots c:ingots/bronze", "Bronze Ingot Alloy of copper and tin"),
            PICK = thing("Bronze Pickaxe", "tconstruct Tinkers' Construct", "c:tools", "Bronze Pickaxe Digs stone"),
            CREME = thing("Crème", "farmersdelight Farmer's Delight", "c:foods", "Crème");

    private static Thing thing(String name, String mod, String tags, String tooltip) {
        return new Thing(Search.plain(name), Search.plain(mod), Search.plain(tags), Search.plain(tooltip));
    }

    private static boolean finds(String typed, Thing t) { return Query.of(typed).finds(t); }

    @Test
    void wordsNarrowAndLookInTheTooltip() {
        assertTrue(finds("bronze ingot", INGOT));
        assertFalse(finds("bronze ingot", PICK));
        assertTrue(finds("tin", INGOT));
        assertTrue(finds("creme", CREME));
    }

    @Test
    void marksSayWhereToLook() {
        assertTrue(finds("@create", INGOT));
        assertFalse(finds("@create", PICK));
        assertTrue(finds("#ingots/bronze", INGOT));
        assertTrue(finds("$digs", PICK));
        assertFalse(finds("$pickaxe digs-up", PICK));
    }

    @Test
    void resourceIdsWorkAlongsideWordsTagsAndExclusions() {
        assertTrue(finds("&test:bronze_ingot @create #ingots -$chisel", INGOT));
        assertFalse(finds("bronze -&test:bronze_ingot", INGOT));
        assertTrue(finds("&bronze_ingot | &bronze_pickaxe", PICK));
        assertFalse(finds("&pickaxe", INGOT));
    }

    @Test
    void aBarOffersAChoiceAndAMinusLeavesOut() {
        assertTrue(finds("ingot | pickaxe", PICK));
        assertFalse(finds("bronze -pickaxe", PICK));
        assertTrue(finds("bronze -pickaxe", INGOT));
        assertFalse(finds("bronze -@create", INGOT));
    }

    @Test
    void quotesKeepWordsTogether() {
        assertTrue(finds("\"bronze ingot\"", INGOT));
        assertFalse(finds("\"ingot bronze\"", INGOT));
        assertTrue(finds("@\"tinkers' construct\"", PICK));
    }

    @Test
    void patternsMatchAndABadOneIsWords() {
        assertTrue(finds("/^bronze (ingot|nugget)$/", INGOT));
        assertFalse(finds("/^ingot/", INGOT));
        assertTrue(finds("-#/tools?$/ bronze", INGOT));
        assertFalse(finds("/ingot[/", PICK));
    }

    @Test
    void nothingTypedFindsEverything() {
        assertTrue(Query.of("  | ").empty());
        assertTrue(finds("", CREME));
        assertTrue(finds("-", CREME));
    }
}
