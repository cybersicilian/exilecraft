package com.cybersicilian.exile.rules.names;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * New names in the manner of a people's own ("markov"): a letter chain of the given order trained on a corpus, so a
 * Settler list of eighty names yields thousands more that sound like them. With {@code novel} the chain never hands
 * back a name already in the corpus (the curated list covers those). Only single words train it.
 */
public final class Markov implements NameGen {
    private static final char START = '^', END = '$';
    private static final int TRIES = 24;

    private final int order, min, max;
    private final boolean novel;
    private final List<String> corpus;
    private final Set<String> known = new HashSet<>();
    private final Map<String, Weighted<Character>> next = new LinkedHashMap<>();

    public Markov(List<String> words, int order, int min, int max, boolean novel) {
        this.order = Math.max(1, order);
        this.min = min;
        this.max = max;
        this.novel = novel;
        this.corpus = words.stream().filter(w -> !w.isBlank() && w.indexOf(' ') < 0).toList();
        Map<String, Map<Character, Double>> counts = new TreeMap<>();
        for (String w : corpus) {
            String s = w.toLowerCase(Locale.ROOT);
            known.add(s);
            String padded = String.valueOf(START).repeat(this.order) + s + END;
            for (int i = this.order; i < padded.length(); i++) {
                counts.computeIfAbsent(padded.substring(i - this.order, i), k -> new TreeMap<>())
                        .merge(padded.charAt(i), 1.0, Double::sum);
            }
        }
        counts.forEach((k, v) -> next.put(k, Weighted.of(v)));
    }

    public int corpusSize() {
        return corpus.size();
    }

    @Override
    public String draw(Draw d) {
        if (corpus.isEmpty()) return "";
        var r = d.rng();
        for (int t = 0; t < TRIES; t++) {
            StringBuilder out = new StringBuilder();
            String key = String.valueOf(START).repeat(order);
            while (out.length() <= max) {
                Weighted<Character> w = next.get(key);
                if (w == null) break;
                char c = w.pick(r);
                if (c == END) break;
                out.append(c);
                key = key.substring(1) + c;
            }
            String s = out.toString();
            if (s.length() >= min && s.length() <= max && !(novel && known.contains(s))) {
                return Spelling.capitalise(s);
            }
        }
        return corpus.get(r.nextInt(corpus.size()));
    }
}
