package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.util.TextSearch;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextSearchTest {
    @Test
    void emptyLineFindsEverything() {
        assertTrue(TextSearch.of("   ").empty());
        assertTrue(TextSearch.of("").finds("Smelter"));
    }

    @Test
    void everyWordInAnyOrderIgnoringCaseAndAccents() {
        TextSearch search = TextSearch.of("PLATE iron");
        assertTrue(search.finds("Iron Plate Reinforced"));
        assertFalse(search.finds("Iron Rod"));
        assertTrue(TextSearch.of("creme").finds("Crème Brûlée"));
    }

    @Test
    void spacingAloneIsTheSameSearch() {
        assertEquals(TextSearch.of("iron plate"), TextSearch.of(" iron   plate "));
    }
}
