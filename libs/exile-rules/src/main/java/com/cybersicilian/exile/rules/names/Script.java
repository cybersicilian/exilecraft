package com.cybersicilian.exile.rules.names;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

/**
 * A tongue's own letters: the font that draws them, and how a word in our letters becomes the font's characters.
 * Figures are written in the tongue's base with Unicode's digits ({@code ↊} ten and {@code ↋} eleven for twelves).
 *
 * <p>Two kinds: {@link Bound}, a hand-made script (Urun's runes, {@link #URUN}), and a script the conlang tool
 * generated from a language's spec ({@link #generated(String)}, reading its {@code script.json}), which spells
 * exactly as {@code tools/conlang/font/structures.py} does: digraphs, an abugida's vowel marks and vowel-killer,
 * syllabary finals, syllable blocks, affix signs and figures in the language's base.
 *
 * <p>The game wraps the result in a component styled with {@link #font()}, or {@link #lineFont()} for a line of
 * chat or a book (a tall generated script has a half-size font for that).
 */
public interface Script {
    /** Urun, cut on the order's stones, bells and tallies. The orders match tools/urun/script/glyphs.py. */
    Script URUN = new Bound("exile_core:urun", Map.of("sh", "ʃ"),
            Map.of('c', "k", 'q', "k", 'w', "v", 'j', "y", 'x', "ks"), 12,
            new Binding("pbmfvtdnszʃkgŋhrly", "aeiou", 0xE100));

    /** The font for inscriptions: signs, stones, banners. */
    String font();

    /** The font for a line of text (chat, books, tooltips); the same as {@link #font()} unless the script is tall. */
    default String lineFont() {
        return font();
    }

    /** Our letters to the font's characters. */
    String spell(String text);

    /** Our letters to the font's characters one by one, nothing bound (for a key that shows each letter alone). */
    default String loose(String text) {
        return spell(text);
    }

    /** A figure in the tongue's base, as the font's digits: 59 in twelves is {@code 4↋}. */
    String figure(long n);

    /** A generated script, from the text of the {@code script.json} that tools/conlang/font writes. */
    static Script generated(String scriptJson) {
        return GeneratedScript.parse(scriptJson);
    }

    /**
     * Bound syllables: consonant {@code c} followed by vowel {@code v} becomes the character
     * {@code first + indexOf(c) * vowels.length() + indexOf(v)}, in the font's Private Use Area.
     */
    record Binding(String consonants, String vowels, int first) {
        public static final Binding NONE = new Binding("", "", 0);

        char bind(char c, char v) {
            return (char) (first + consonants.indexOf(c) * vowels.length() + vowels.indexOf(v));
        }

        boolean binds(char c, char v) {
            return consonants.indexOf(c) >= 0 && vowels.indexOf(v) >= 0;
        }
    }

    /**
     * A hand-made script: one sound written with two of our letters becomes one character ({@code sh} to
     * {@code ʃ}), letters the tongue lacks fold onto its own (names only), and a consonant and the vowel after it can
     * be bound into one character ({@link Binding}), the vowel cut as a mark over the consonant. The Urun font is
     * drawn by {@code tools/urun/script/glyphs.py}; {@code docs/urun-script.md} describes it.
     */
    record Bound(String font, Map<String, String> digraphs, Map<Character, String> fold, int base, Binding binding)
            implements Script {
        static final String DIGITS = "0123456789↊↋";

        public Bound {
            if (base < 2 || base > DIGITS.length()) throw new IllegalArgumentException("base " + base);
            digraphs = Map.copyOf(digraphs);
            fold = Map.copyOf(fold);
            binding = binding == null ? Binding.NONE : binding;
        }

        /** Our letters to the font's characters, each consonant bound with the vowel after it. */
        @Override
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

        @Override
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

        @Override
        public String figure(long n) {
            if (n < 0) return "-" + figure(-n);
            if (n < base) return String.valueOf(DIGITS.charAt((int) n));
            return figure(n / base) + DIGITS.charAt((int) (n % base));
        }
    }
}
