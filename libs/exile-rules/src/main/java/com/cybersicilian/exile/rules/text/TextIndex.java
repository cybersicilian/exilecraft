package com.cybersicilian.exile.rules.text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Rows with their search text made {@link Search#plain} once, so a search line can scan every row on each keystroke
 * without normalizing anything again. Finds keep the rows' order. Building costs one pass over the rows and holds one
 * short string each: far less than a suffix array, which is why the creative window searches through one of these.
 */
public final class TextIndex<T> {
    private final List<T> rows;
    private final String[] text;

    /** {@code words}: everything a row can be found by. */
    public TextIndex(List<T> rows, Function<T, String> words) {
        this.rows = List.copyOf(rows);
        text = new String[this.rows.size()];
        for (int i = 0; i < text.length; i++) text[i] = Search.plain(words.apply(this.rows.get(i)));
    }

    public int size() { return rows.size(); }

    /** The rows the search finds, in order; every row for an empty search. */
    public List<T> find(Search search) {
        if (search.empty()) return rows;
        List<T> out = new ArrayList<>();
        for (int i = 0; i < text.length; i++) if (search.findsPlain(text[i])) out.add(rows.get(i));
        return out;
    }

    public List<T> find(String typed) { return find(Search.of(typed)); }
}
