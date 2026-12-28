package com.cybersicilian.exile.rules.recipes;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BrowseGroupsTest {
    private final BrowseGroups<String> rows = new BrowseGroups<>();

    private List<String> visible() {
        return IntStream.range(0, rows.size()).mapToObj(rows::get).toList();
    }

    @Test void discoveriesPreserveRealRecipesAndNeverOfferAnUnknownMaterial() {
        rows.add("walnut", "chair", false);
        rows.add("cupboard", null, false);
        rows.toggle(0);
        assertEquals(List.of("walnut", "cupboard"), visible());
        rows.add("oak", "chair", true);
        assertEquals(List.of("oak", "cupboard"), visible());
        rows.toggle(0);
        rows.add("ash", "chair", false);
        assertEquals(List.of("oak", "walnut", "oak", "ash", "cupboard"), visible());
        assertEquals(3, rows.choices(0));
        assertEquals(0, rows.choices(2));
        rows.toggle(0);
        assertEquals(List.of("oak", "cupboard"), visible());
    }

    @Test void secondGroupOpensByItsVisiblePosition() {
        for (String key : List.of("bench", "desk")) {
            rows.add("elm " + key, key, false);
            rows.add("yew " + key, key, false);
        }
        rows.toggle(0);
        assertEquals(2, rows.choices(3));
        rows.toggle(3);
        assertTrue(rows.expanded(1));
        assertEquals(List.of("elm bench", "elm desk", "elm desk", "yew desk"), visible());
    }
}
