package com.cybersicilian.exile.rules.hints;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class RecentHintsTest {
    private static Hint hint(String id, String text) { return new Hint(id, "look", null, text, 0, 0, null); }

    private static final HintBook BOOK = new HintBook(List.of(hint("a", "A"), hint("b", "B"), hint("b2", "B"),
            hint("c", "C"), hint("d", "D"), hint("e", "E")));

    @Test
    void newestFirstAndNoMoreThanItKeeps() {
        assertEquals(List.of("E", "D", "C", "B"), RecentHints.of(List.of("a", "b", "c", "d", "e"), BOOK));
    }

    @Test
    void passesOverHintsGoneFromTheBook() {
        assertEquals(List.of("C", "A"), RecentHints.of(List.of("a", "gone", "c"), BOOK));
    }

    @Test
    void theSameLineCountsOnce() {
        assertEquals(List.of("B", "A"), RecentHints.of(List.of("a", "b", "b2"), BOOK));
    }

    @Test
    void nothingMetIsEmpty() {
        assertEquals(List.of(), RecentHints.of(List.of(), BOOK));
    }
}
