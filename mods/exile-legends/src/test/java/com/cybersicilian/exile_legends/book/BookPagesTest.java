package com.cybersicilian.exile_legends.book;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookPagesTest {
    @Test
    void fillsByLinesWithBlankLinesBetween() {
        // 3 + 1 + 3 + 1 + 3 = 11 lines; a fourth 3-line entry would need 15 > 14.
        List<List<Integer>> pages = BookPages.pack(List.of(3, 3, 3, 3), 14, 6, 20);
        assertEquals(List.of(List.of(0, 1, 2), List.of(3)), pages);
    }

    @Test
    void capsEntriesPerPageAndPages() {
        List<Integer> ones = new ArrayList<>(Collections.nCopies(200, 1));
        List<List<Integer>> pages = BookPages.pack(ones, 14, 6, 20);
        assertEquals(20, pages.size());
        assertEquals(6, pages.get(0).size());
        assertEquals(List.of(6, 7, 8, 9, 10, 11), pages.get(1));
    }

    @Test
    void oversizedEntryGetsItsOwnPage() {
        assertEquals(List.of(List.of(0), List.of(1), List.of(2)), BookPages.pack(List.of(2, 30, 2), 14, 6, 20));
        assertEquals(List.of(), BookPages.pack(List.of(), 14, 6, 20));
    }
}
