package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.story.facts.Said.Slot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The code half of the fact check for a written sentence (docs/exile-ai.md § The three faculties): every slot it uses is
 * one the fact sheet gave, and it holds no name, number or date of its own. A word that starts with a capital anywhere
 * but a sentence's start is taken for a name the writer made up; a digit for a number or date it made up. Templates
 * pass the same check, so a world told offline reads by the same rules.
 */
public final class Wording {
    private static final Pattern SLOT = Pattern.compile("\\{([a-z][a-z0-9_]*)}");
    private static final Pattern WORD = Pattern.compile("[\\p{L}][\\p{L}'-]*");
    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*\\d|\\d");
    private static final Set<String> ALWAYS = Set.of("I");

    private Wording() {
    }

    /** Why the text can't be kept; empty when it can. */
    public static List<String> problems(String text, Set<String> slots) {
        List<String> out = new ArrayList<>();
        Matcher m = SLOT.matcher(text);
        while (m.find()) if (!slots.contains(m.group(1))) out.add("no such slot: {" + m.group(1) + "}");
        String bare = SLOT.matcher(text).replaceAll("x");
        if (bare.indexOf('{') >= 0 || bare.indexOf('}') >= 0) out.add("a broken slot");
        for (int i = 0; i < bare.length(); i++) {
            if (Character.isDigit(bare.charAt(i))) {
                out.add("a number of its own");
                break;
            }
        }
        Matcher w = WORD.matcher(bare);
        while (w.find()) {
            String word = w.group();
            if (Character.isUpperCase(word.charAt(0)) && !ALWAYS.contains(word) && !opens(bare, w.start())) {
                out.add("a name of its own: " + word);
            }
        }
        return out;
    }

    /**
     * The check for text already filled (#1634, docs/lore-generation.md rule 4): every name (a word with a capital
     * anywhere but a sentence's start) and every number in it must stand in one of {@code facts} (the ledger's and the
     * geography's strings the text was written from) or, for names, in {@code lexicon} (the authored spine's own words:
     * the Starwatch, the Foundry). Returns what it found that neither holds; empty when the text says only what happened.
     * A backed name's possessive is that name ("Sabeth's bench" from the fact "Sabeth"); a name that holds an
     * apostrophe of its own (Widow's Ford) is still matched whole first.
     */
    public static List<String> unbacked(String text, Collection<String> facts, Set<String> lexicon) {
        Set<String> words = new HashSet<>(lexicon);
        Set<String> numbers = new HashSet<>();
        for (String f : facts) {
            Matcher w = WORD.matcher(f);
            while (w.find()) words.add(w.group());
            Matcher d = NUMBER.matcher(f);
            while (d.find()) numbers.add(d.group());
        }
        List<String> out = new ArrayList<>();
        Matcher w = WORD.matcher(text);
        while (w.find()) {
            String word = w.group();
            if (Character.isUpperCase(word.charAt(0)) && !ALWAYS.contains(word) && !opens(text, w.start())
                    && !words.contains(word) && !words.contains(owner(word))) out.add("a name from nowhere: " + word);
        }
        Matcher d = NUMBER.matcher(text);
        while (d.find()) if (!numbers.contains(d.group())) out.add("a number from nowhere: " + d.group());
        return out;
    }

    /** A possessive's owner: the word less a closing {@code 's} or {@code '}; the word itself when it is no possessive. */
    private static String owner(String word) {
        if (word.endsWith("'s")) return word.substring(0, word.length() - 2);
        if (word.endsWith("'")) return word.substring(0, word.length() - 1);
        return word;
    }

    /**
     * True when position {@code i} begins a sentence: the text's start, after a stop, a colon or a dash, or a line's start
     * (a page's paragraph, a signature).
     */
    private static boolean opens(String s, int i) {
        int j = i - 1;
        while (j >= 0 && (s.charAt(j) == ' ' || s.charAt(j) == '"' || s.charAt(j) == '\'')) j--;
        return j < 0 || ".!?:—\n".indexOf(s.charAt(j)) >= 0;
    }

    /** The text with its slots filled; a slot the sentence lacks stays as written. */
    public static String fill(Said said, Function<Slot, String> name) {
        Matcher m = SLOT.matcher(said.text());
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            Slot s = said.slots().get(m.group(1));
            m.appendReplacement(b, Matcher.quoteReplacement(s == null ? m.group() : name.apply(s)));
        }
        m.appendTail(b);
        return capital(b.toString());
    }

    /** A closed-list phrase with its {@code {about}} renamed to {@code slot}, so several phrases share one sentence. */
    static String as(String phrase, String slot) {
        return phrase.replace("{about}", "{" + slot + "}");
    }

    /** A sentence and the slots its phrases use, those it doesn't dropped. */
    static Said said(String text, Map<String, Slot> slots) {
        Map<String, Slot> used = new TreeMap<>();
        Matcher m = SLOT.matcher(text);
        while (m.find()) if (slots.containsKey(m.group(1))) used.put(m.group(1), slots.get(m.group(1)));
        return Said.of(text, used);
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
