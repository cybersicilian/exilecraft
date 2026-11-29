package com.cybersicilian.exile_legends.book;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays Chronicle entries out on book pages: as many whole entries as fit a page's lines (a blank line between
 * them), at most {@link #PER_PAGE} to a page and {@link #MAX_PAGES} pages. An entry too long for any page gets a
 * page to itself. No Minecraft types; the client measures each entry's lines with its font.
 */
public final class BookPages {
    /** Lines on a vanilla book page (128 px of text at 9 px a line). */
    public static final int LINES_PER_PAGE = 14;
    public static final int PER_PAGE = 6;
    public static final int MAX_PAGES = 20;
    /** The most entries the server sends: enough to fill every page. */
    public static final int MAX_ENTRIES = PER_PAGE * MAX_PAGES;

    private BookPages() {}

    /** Groups entry indexes into pages, given how many lines each entry takes. */
    public static List<List<Integer>> pack(List<Integer> lineCounts, int maxLines, int perPage, int maxPages) {
        List<List<Integer>> pages = new ArrayList<>();
        List<Integer> page = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < lineCounts.size(); i++) {
            int lines = Math.max(1, lineCounts.get(i));
            int needed = page.isEmpty() ? lines : used + 1 + lines;
            if (!page.isEmpty() && (needed > maxLines || page.size() >= perPage)) {
                pages.add(page);
                if (pages.size() >= maxPages) return pages;
                page = new ArrayList<>();
                needed = lines;
            }
            page.add(i);
            used = needed;
        }
        if (!page.isEmpty() && pages.size() < maxPages) pages.add(page);
        return pages;
    }
}
