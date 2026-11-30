package com.cybersicilian.exile_wilderness.geo;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One culture's way of naming: word recipes (a stem is a few slots of parts, each slot taken with its chance) and
 * forms per feature ("the %sbourne" for a Settler river, "Mount %s" for a Starwatch peak). Everything is drawn from a
 * hash, so a feature's name is a pure function of its key. No Minecraft types; the tables are data (voices.json).
 */
public record Voice(String id, Map<String, List<Slot>> words, Map<String, List<String>> forms) {
    /** One slot of a word: a list of parts, taken with the given chance (1 = always). */
    public record Slot(List<String> parts, double chance) {
    }

    /** A word from the named recipe ("stem", "place", "given"), drawn from h; a voice without the recipe uses its stem. */
    public String word(String recipe, long h) {
        List<Slot> slots = words.get(recipe);
        if ((slots == null || slots.isEmpty()) && !"stem".equals(recipe)) {
            slots = words.get("stem");
        }
        if (slots == null || slots.isEmpty()) {
            throw new IllegalArgumentException("Voice " + id + " has no word recipe " + recipe);
        }
        String out = "";
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            long hi = Seeded.mix(h, i * 2 + 1);
            if (s.parts().isEmpty() || (s.chance() < 1 && Seeded.unit(Seeded.mix(h, i * 2 + 2)) >= s.chance())) {
                continue;
            }
            out = glue(out, s.parts().get(Seeded.index(hi, s.parts().size())));
        }
        return capitalise(collapse(out));
    }

    public boolean hasForm(String feature) {
        List<String> f = forms.get(feature);
        return f != null && !f.isEmpty();
    }

    /** The stem put into one of the feature's forms, chosen by h. */
    public String form(String feature, String stem, long h) {
        List<String> list = forms.get(feature);
        if (list == null || list.isEmpty()) {
            throw new IllegalArgumentException("Voice " + id + " has no form for " + feature);
        }
        return apply(list.get(Seeded.index(Seeded.mix(h, 77), list.size())), stem);
    }

    /**
     * One of the feature's forms with each {recipe} token filled by a word of that recipe, each drawn apart: a
     * person is "{given} {place}" for a Settler, "{given} the {epithet}" for the Hollowed.
     */
    public String compose(String feature, long h) {
        List<String> list = forms.get(feature);
        if (list == null || list.isEmpty()) {
            throw new IllegalArgumentException("Voice " + id + " has no form for " + feature);
        }
        String p = list.get(Seeded.index(Seeded.mix(h, 77), list.size()));
        StringBuilder out = new StringBuilder();
        int i = 0;
        for (int salt = 101; ; salt++) {
            int open = p.indexOf('{', i);
            int close = open < 0 ? -1 : p.indexOf('}', open);
            if (close < 0) {
                out.append(p.substring(i));
                return collapse(out.toString());
            }
            out.append(p, i, open).append(word(p.substring(open + 1, close), Seeded.mix(h, salt)));
            i = close + 1;
        }
    }

    /** Puts a stem into a pattern at %s; a part glued to the stem ("%sford") is joined with the seam tidied. */
    public static String apply(String pattern, String stem) {
        int at = pattern.indexOf("%s");
        if (at < 0) {
            return pattern;
        }
        String before = pattern.substring(0, at);
        String after = pattern.substring(at + 2);
        String body = !after.isEmpty() && Character.isLetter(after.charAt(0)) ? glue(stem, after) : stem + after;
        return collapse(before + body);
    }

    /** Joins two parts, dropping a doubled letter at the seam where it would read wrong (Mill + ley, Ae + ella). */
    static String glue(String a, String b) {
        if (a.isEmpty()) {
            return b;
        }
        if (b.isEmpty()) {
            return a;
        }
        char last = Character.toLowerCase(a.charAt(a.length() - 1));
        char first = Character.toLowerCase(b.charAt(0));
        boolean doubled = a.length() > 1 && Character.toLowerCase(a.charAt(a.length() - 2)) == last;
        if (last == first && (doubled || "aeiouy".indexOf(last) >= 0)) {
            return a + b.substring(1);
        }
        return a + b;
    }

    /** No letter three times running. */
    static String collapse(String s) {
        // A run of four or more vowels (Orieael, Naeion) keeps its first and last: Oriel, Naon.
        return s.replaceAll("(?i)([a-z])\\1\\1+", "$1$1").replaceAll("(?i)([aeiou])[aeiou]{2,}([aeiou])", "$1$2");
    }

    public static String capitalise(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
