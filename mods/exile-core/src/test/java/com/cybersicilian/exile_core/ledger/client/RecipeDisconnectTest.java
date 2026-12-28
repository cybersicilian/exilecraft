package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.recipes.Catalogue;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecipeDisconnectTest {
    @Test
    void forgetsResultsAndRecountsEvenWhenTheSourceIsReused() {
        var lines = new CataloguePage.Lines();
        lines.find("iron");
        var rows = List.of(Catalogue.words(null));
        boolean[] matches = {true};
        var filter = new ListSearch.Filter<Catalogue.Entry>("group", "key", null, null, row -> matches[0]);
        var filters = List.of(filter);
        lines.stepCounts(rows, filters);
        assertEquals(1, lines.count(filter, rows));
        matches[0] = false;
        lines.discardResults();
        assertEquals("iron", lines.typed());
        assertTrue(lines.kept().isEmpty());
        lines.stepCounts(rows, filters);
        assertEquals(0, lines.count(filter, rows));
    }

    @Test
    void cannotNavigateToARecipeFromThePreviousServer() {
        var page = new RecipesPage(null);
        try {
            page.show(RecipeView.of(List.of()));
            page.show(RecipeView.of(List.of()));
            assertTrue(page.back());
            page.show(RecipeView.of(List.of()));
            assertTrue(RecipesPage.any());
            RecipesPage.disconnected();
            assertFalse(RecipesPage.any());
            assertFalse(page.back());
        } finally {
            RecipesPage.disconnected();
        }
    }
}
