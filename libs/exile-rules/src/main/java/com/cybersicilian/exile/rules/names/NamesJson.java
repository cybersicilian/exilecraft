package com.cybersicilian.exile.rules.names;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads naming data (docs/naming.md): a culture file's corpora, parts and forms, and the generators they are made
 * of. A generator is a list of words, an object of word weights, or an object with a {@code kind}: list, syllabic,
 * phonetic, markov, derived or mix. Bad data throws {@link IllegalArgumentException} naming what was wrong.
 */
final class NamesJson {
    private NamesJson() {}

    static Culture culture(String id, String text) {
        Map<String, Object> o = object(Json.parse(text), id);
        Map<String, List<String>> corpora = new LinkedHashMap<>();
        object(o.getOrDefault("corpora", Map.of()), id + " corpora").forEach((k, v) -> corpora.put(k, strings(v, id + " corpus " + k)));
        Map<String, NameGen> parts = new LinkedHashMap<>();
        object(o.getOrDefault("parts", Map.of()), id + " parts").forEach((k, v) -> parts.put(k, gen(v, corpora, id + " part " + k)));
        Map<String, Weighted<String>> forms = new LinkedHashMap<>();
        object(o.getOrDefault("forms", Map.of()), id + " forms").forEach((k, v) -> forms.put(k, weighted(v, id + " form " + k)));
        String title = o.get("title") instanceof String s ? s : id;
        return new Culture(id, title, parts, forms);
    }

    static NameGen gen(Object j, Map<String, List<String>> corpora, String where) {
        if (j instanceof List<?> || (j instanceof Map<?, ?> m && !m.containsKey("kind"))) return new NameGen.Pick(weighted(j, where));
        Map<String, Object> o = object(j, where);
        String kind = String.valueOf(o.get("kind"));
        return switch (kind) {
            case "list" -> new NameGen.Pick(o.containsKey("corpus") ? Weighted.uniform(corpus(o.get("corpus"), corpora, where))
                    : weighted(o.get("names"), where));
            case "syllabic" -> {
                List<NameGen.Slot> slots = new ArrayList<>();
                for (Object s : list(o.get("slots"), where + " slots")) {
                    Map<String, Object> so = object(s, where + " slot");
                    slots.add(new NameGen.Slot(weighted(so.get("parts"), where + " slot parts"), num(so.get("chance"), 1)));
                }
                yield new NameGen.Slots(slots);
            }
            case "phonetic" -> {
                double coda = num(o.get("coda_chance"), 0.3);
                yield new Phonetic(weighted(o.get("onsets"), where + " onsets"), weighted(o.get("nuclei"), where + " nuclei"),
                        weightedOr(o.get("codas"), where), weightedOr(o.get("endings"), where), syllables(o.get("syllables"), where),
                        num(o.get("onset_chance"), 0.85), coda, num(o.get("final_coda_chance"), coda));
            }
            case "markov" -> new Markov(o.containsKey("corpus") ? corpus(o.get("corpus"), corpora, where) : strings(o.get("names"), where),
                    (int) num(o.get("order"), 2), (int) num(o.get("min"), 3), (int) num(o.get("max"), 10),
                    !Boolean.FALSE.equals(o.get("novel")));
            case "derived" -> new NameGen.Derive(String.valueOf(o.get("from")), weighted(o.get("forms"), where + " forms"));
            case "mix" -> {
                Map<NameGen, Double> of = new LinkedHashMap<>();
                for (Object e : list(o.get("of"), where + " of")) of.put(gen(e, corpora, where), num(object(e, where).get("weight"), 1));
                yield new NameGen.Mix(Weighted.of(of));
            }
            default -> throw new IllegalArgumentException(where + ": unknown kind '" + kind + "'");
        };
    }

    /** Words by weight: a list (all equal), an object of word: weight, or one word. */
    static Weighted<String> weighted(Object j, String where) {
        if (j instanceof String s) return Weighted.uniform(List.of(s));
        if (j instanceof List<?>) return Weighted.uniform(strings(j, where));
        Map<String, Double> w = new LinkedHashMap<>();
        object(j, where).forEach((k, v) -> w.put(k, num(v, 1)));
        if (w.isEmpty()) throw new IllegalArgumentException(where + ": empty");
        return Weighted.of(w);
    }

    private static Weighted<String> weightedOr(Object j, String where) {
        return j == null ? Weighted.uniform(List.of()) : weighted(j, where);
    }

    private static Weighted<Integer> syllables(Object j, String where) {
        if (j == null) return Weighted.of(Map.of(2, 1.0));
        if (j instanceof List<?> l) return Weighted.uniform(l.stream().map(x -> (int) num(x, 2)).toList());
        Map<Integer, Double> w = new LinkedHashMap<>();
        object(j, where + " syllables").forEach((k, v) -> w.put(Integer.parseInt(k), num(v, 1)));
        return Weighted.of(w);
    }

    private static List<String> corpus(Object ref, Map<String, List<String>> corpora, String where) {
        List<String> out = new ArrayList<>();
        for (String name : ref instanceof String s ? List.of(s) : strings(ref, where)) {
            List<String> c = corpora.get(name);
            if (c == null) throw new IllegalArgumentException(where + ": no corpus '" + name + "'");
            out.addAll(c);
        }
        return out;
    }

    static List<String> strings(Object j, String where) {
        return list(j, where).stream().map(String::valueOf).toList();
    }

    static List<?> list(Object j, String where) {
        if (j instanceof List<?> l) return l;
        throw new IllegalArgumentException(where + ": expected a list");
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object j, String where) {
        if (j instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new IllegalArgumentException(where + ": expected an object");
    }

    static double num(Object j, double fallback) {
        return j instanceof Number n ? n.doubleValue() : fallback;
    }
}
