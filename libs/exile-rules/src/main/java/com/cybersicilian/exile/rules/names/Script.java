package com.cybersicilian.exile.rules.names;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

/**
 * A tongue's own letters: the font that draws them, and how a word in our letters becomes the font's characters.
 * One sound written with two of our letters becomes one character ({@code sh} to {@code ʃ}), letters the tongue
 * lacks fold onto its own (names only), and figures are written in the tongue's base with Unicode's digits
 * ({@code ↊} ten and {@code ↋} eleven for twelves). A consonant and the vowel after it can be bound into one
 * character ({@link Binding}), the vowel cut as a mark over the consonant.
 *
 * <p>The game wraps the result in a component styled with {@link #font()}. The Urun font is drawn by
 * {@code tools/urun/script/glyphs.py}; {@code docs/urun-script.md} describes it.
 */
public record Script(String font, Map<String, String> digraphs, Map<Character, String> fold, int base,
                     Binding binding) {
    private static final String DIGITS = "0123456789↊↋";

    /**
     * Bound syllables: consonant {@code c} followed by vowel {@code v} becomes the character
     * {@code first + indexOf(c) * vowels.length() + indexOf(v)}, in the font's Private Use Area.
     */
    public record Binding(String consonants, String vowels, int first) {
        public static final Binding NONE = new Binding("", "", 0);

        char bind(char c, char v) {
            return (char) (first + consonants.indexOf(c) * vowels.length() + vowels.indexOf(v));
        }

        boolean binds(char c, char v) {
            return consonants.indexOf(c) >= 0 && vowels.indexOf(v) >= 0;
        }
    }

    /** Urun, cut on the order's stones, bells and tallies. The orders match tools/urun/script/glyphs.py. */
    public static final Script URUN = new Script("exile_core:urun", Map.of("sh", "ʃ"),
            Map.of('c', "k", 'q', "k", 'w', "v", 'j', "y", 'x', "ks"), 12,
            new Binding("pbmfvtdnszʃkgŋhrly", "aeiou", 0xE100));

    public Script {
        if (base < 2 || base > DIGITS.length()) throw new IllegalArgumentException("base " + base);
        digraphs = Map.copyOf(digraphs);
        fold = Map.copyOf(fold);
        binding = binding == null ? Binding.NONE : binding;
    }

    /** Our letters to the font's characters, each consonant bound with the vowel after it. */
    public String spell(String text) {
        String s = loose(text);
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (i + 1 < s.length() && binding.binds(c, s.charAt(i + 1))) {
                out.append(binding.bind(c, s.charAt(++i)));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Our letters to the font's runes one by one, nothing bound (for a key that shows each letter alone). */
    public String loose(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        for (String d : digraphs.keySet().stream().sorted(Comparator.comparingInt(String::length).reversed()).toList()) {
            s = s.replace(d, digraphs.get(d)); // longest first, so "tsh" is never read as "t" + "sh"
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            String f = fold.get(c);
            out.append(f != null ? f : String.valueOf(c));
        }
        return out.toString();
    }

    /** A figure in the tongue's base, as the font's digits: 59 in twelves is {@code 4↋}. */
    public String figure(long n) {
        if (n < 0) return "-" + figure(-n);
        if (n < base) return String.valueOf(DIGITS.charAt((int) n));
        return figure(n / base) + DIGITS.charAt((int) (n % base));
    }
}
