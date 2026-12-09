package io.github.stainlessstasis.manifold.util;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a player typed into a search line: each word, in any order, has to appear somewhere in a row's text. Capitals and
 * accents do not matter, and an empty line finds everything.
 *
 * <p>The same rule as the pack's {@code com.cybersicilian.exile.rules.text.Search} (Ledger, shop, atlas), kept here
 * because Manifold is a mod of its own that neither needs Exile Core nor may carry exile-rules' package a second time
 * (#1752). Change both together.
 */
public record TextSearch(List<String> words) {
    public static final TextSearch ALL = new TextSearch(List.of());

    public static TextSearch of(String typed) {
        return new TextSearch(Arrays.stream(plain(typed).split("\\s+")).filter(w -> !w.isEmpty()).toList());
    }

    public boolean empty() { return words.isEmpty(); }

    public boolean finds(String text) {
        if (words.isEmpty()) return true;
        String in = plain(text);
        return words.stream().allMatch(in::contains);
    }

    /** Lower case without accents: the form both sides of a search are compared in. */
    public static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
