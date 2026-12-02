package com.cybersicilian.exile_wilderness.geo;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One culture's way of naming: word recipes (a stem is a few slots of parts, each slot taken with its chance) and
 * forms per feature ("the %sbourne" for a Settler river, "Mount %s" for a Starwatch peak). Everything is drawn from a
 * hash, so a feature's name is a pure function of its key. No Minecraft types; the tables are data (voices.json).
 * Voices name the land and the landmarks. In game their words come from the source, Exile Core's name engine, which
 * names the people too (docs/naming.md); the word tables answer when it has none.
 */
public record Voice(String id, Map<String, List<Slot>> words, Map<String, List<String>> forms, WordSource source) {
    /** A glued name longer than this is set apart in two words, when its ending can stand as one. */
    private static final int GLUED_MAX = 12;
    /** A glued name longer than this leaves off an ending too short to stand as a word. */
    private static final int SHORT_MAX = 10;
    /** The shortest ending that can stand as a word of its own (dale, wood, not by or ham). */
    private static final int STANDALONE = 4;

    /** One slot of a word: a list of parts, taken with the given chance (1 = always). */
    public record Slot(List<String> parts, double chance) {
    }

    /**
     * A word from the named recipe ("stem", "place"), drawn from h: the source's, else one from the tables; a voice
     * without the recipe uses its stem.
     */
    public String word(String recipe, long h) {
        String sourced = source.word(id, recipe, h);
        if (!sourced.isEmpty()) {
            return capitalise(collapse(sourced));
        }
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

    /** Puts a stem into a pattern at %s; a part glued to the stem ("%sford") is joined with the seam tidied. */
    public static String apply(String pattern, String stem) {
        int at = pattern.indexOf("%s");
        if (at < 0) {
            return pattern;
        }
        String before = pattern.substring(0, at);
        String after = pattern.substring(at + 2);
        String body = !after.isEmpty() && Character.isLetter(after.charAt(0)) ? join(stem, after) : stem + after;
        return collapse(before + body);
    }

    /**
     * Glues an ending on; when the whole would run too long, sets the ending apart if it can stand as a word, else
     * leaves it off: Ashdale and Ashton, but Witchridge Dale and Silverhallow.
     */
    private static String join(String stem, String after) {
        int end = 0;
        while (end < after.length() && Character.isLetter(after.charAt(end))) {
            end++;
        }
        int length = stem.length() + end;
        if (end >= STANDALONE) {
            return length > GLUED_MAX ? stem + " " + capitalise(after) : glue(stem, after);
        }
        return length > SHORT_MAX ? stem + after.substring(end) : glue(stem, after);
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
