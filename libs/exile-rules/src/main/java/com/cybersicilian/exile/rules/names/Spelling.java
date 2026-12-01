package com.cybersicilian.exile.rules.names;

import java.util.List;
import java.util.Locale;

/**
 * How generated words are joined and which ones read as names. Joins drop a doubled letter at the seam (Mill + ley),
 * runs collapse (no letter three times, no four vowels together), and {@link #ok} turns away what no one could say
 * (four consonants running, a stray symbol) and anything that holds a denied piece.
 */
public record Spelling(List<String> deny, int minLength, int maxLength) {
    public static final Spelling PLAIN = new Spelling(List.of(), 2, 14);

    public Spelling {
        deny = deny.stream().map(s -> s.toLowerCase(Locale.ROOT)).filter(s -> !s.isBlank()).toList();
    }

    /** True when every word of the name reads as a name: letters with an inner apostrophe or hyphen, sayable, allowed. */
    public boolean ok(String name) {
        if (name == null || name.isBlank()) return false;
        for (String word : name.trim().split(" +")) {
            if (!wordOk(word)) return false;
        }
        return true;
    }

    private boolean wordOk(String word) {
        String letters = word.replaceAll("['-]", "");
        if (!word.matches("[A-Za-z]+(['-][A-Za-z]+)*")) return false;
        String lower = letters.toLowerCase(Locale.ROOT);
        for (String d : deny) if (lower.contains(d)) return false;
        // Short particles ("of", "the", "ap") are fine; a coined word keeps to the length limits.
        if (letters.length() > maxLength) return false;
        if (letters.length() < minLength && !Character.isLowerCase(word.charAt(0))) return false;
        // A digraph (th, gh, ck...) is one sound, so Brightfell's g-h-t-f is three consonants, not four.
        String sounds = lower.replaceAll("th|gh|sh|ch|ck|ph|wh|ng|qu", "C");
        int consonants = 0, vowels = 0;
        for (char c : sounds.toCharArray()) {
            if (vowel(c)) {
                vowels++;
                consonants = 0;
            } else {
                consonants++;
                vowels = 0;
            }
            if (consonants > 4 || vowels > 3) return false;
        }
        return !lower.matches(".*([a-z])\\1\\1.*");
    }

    static boolean vowel(char c) {
        return "aeiouy".indexOf(Character.toLowerCase(c)) >= 0;
    }

    /** Joins two parts, dropping a doubled letter at the seam where it would read wrong (Mill + ley, Ae + ella). */
    public static String glue(String a, String b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        char last = Character.toLowerCase(a.charAt(a.length() - 1));
        char first = Character.toLowerCase(b.charAt(0));
        boolean doubled = a.length() > 1 && Character.toLowerCase(a.charAt(a.length() - 2)) == last;
        if (last == first && (doubled || vowel(last))) return a + b.substring(1);
        return a + b;
    }

    /** No letter three times running; a run of four or more vowels keeps its first and last. */
    public static String collapse(String s) {
        return s.replaceAll("(?i)([a-z])\\1\\1+", "$1$1").replaceAll("(?i)([aeiou])[aeiou]{2,}([aeiou])", "$1$2");
    }

    public static String capitalise(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** Puts a word into a pattern at %s; a part glued to it ("%sson") joins with the seam tidied. */
    public static String apply(String pattern, String word) {
        int at = pattern.indexOf("%s");
        if (at < 0) return pattern;
        String before = pattern.substring(0, at);
        String after = pattern.substring(at + 2);
        String body = !after.isEmpty() && Character.isLetter(after.charAt(0)) ? glue(word, after) : word + after;
        return collapse(before + body);
    }
}
