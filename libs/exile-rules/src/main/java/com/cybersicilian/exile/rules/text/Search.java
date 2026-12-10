package com.cybersicilian.exile.rules.text;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a player typed into a search line: each word, in any order, has to appear somewhere in a row's text. Capitals and
 * accents do not matter, and an empty line finds everything.
 */
public record Search(List<String> words) {
    public static Search of(String typed) {
        return new Search(Arrays.stream(plain(typed).split("\\s+")).filter(w -> !w.isEmpty()).toList());
    }

    public boolean empty() { return words.isEmpty(); }

    public boolean finds(String text) {
        return words.isEmpty() || findsPlain(plain(text));
    }

    /** {@link #finds} for text already made {@link #plain}: what an index that keeps its rows plain scans with. */
    public boolean findsPlain(String plainText) {
        for (String w : words) if (!plainText.contains(w)) return false;
        return true;
    }

    /** Lower case without accents: the form both sides of a search are compared in. */
    public static String plain(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x80) return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        }
        return s.toLowerCase(Locale.ROOT);   // plain ASCII has no accents to strip
    }
}
