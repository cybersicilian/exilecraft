package com.cybersicilian.exile.rules.text;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SearchTest {
    @Test
    void everyWordHasToAppearInAnyOrder() {
        Search s = Search.of("  forest  Wolf ");
        assertTrue(s.finds("Dire Wolf, Canis lupus, Dark Forest"));
        assertFalse(s.finds("Dire Wolf, Canis lupus, Taiga"));
    }

    @Test
    void aWordMayBePartOfOne() {
        assertTrue(Search.of("creep").finds("Creeper"));
        assertFalse(Search.of("creepers").finds("Creeper"));
    }

    @Test
    void accentsAndCapitalsDoNotMatter() {
        assertTrue(Search.of("émile").finds("EMILE the cooper"));
        assertTrue(Search.of("emile").finds("Émile the cooper"));
    }

    @Test
    void anEmptyLineFindsEverything() {
        assertTrue(Search.of("   ").empty());
        assertTrue(Search.of("").finds("anything"));
    }
}
