package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.ai.ClaimJudge.Stance;
import com.cybersicilian.exile.rules.ai.ClaimJudge.Verdict;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The fact check (docs/exile-ai.md rule 2, #1656), in two passes. {@link #problems} is the code pass, with no model
 * call: every claim cites a fact on the sheet, every number in the text is a number the sheet holds, and every
 * capitalised word inside a sentence is part of a name the sheet gave. {@link #kept} is the judge's pass: a piece is
 * kept when every claim is "supports" at {@link #KEEP} or higher. A word that opens a sentence is capitalised anyway,
 * so an invented name there is left to the judge.
 */
public final class FactCheck {
    /** The confidence a "supports" needs (TypeSafe's citation-check pattern). */
    public static final double KEEP = 0.8;

    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final Pattern WORD = Pattern.compile("[\\p{L}][\\p{L}'\\u2019-]*");

    private FactCheck() {
    }

    /** What the code pass finds wrong, in plain words fit for a rewrite note; empty when the piece may go to the judge. */
    public static List<String> problems(Sheet sheet, Piece piece) {
        List<String> out = new ArrayList<>();
        if (piece.text().isBlank()) out.add("the text is empty");
        if (piece.claims().isEmpty()) out.add("the text cites no fact");
        for (Piece.Claim c : piece.claims()) {
            if (sheet.fact(c.fact()).isEmpty()) out.add("no fact " + c.fact() + " for: " + c.text());
        }
        Set<String> numbers = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (String n : sheet.names()) words(n, names);
        for (Sheet.Fact f : sheet.facts()) {
            numbers(f.text(), numbers);
            numbers(f.date(), numbers);
            words(f.date(), names);
        }
        for (String n : sheet.names()) numbers(n, numbers);
        Set<String> seen = new HashSet<>();
        Set<String> told = new HashSet<>();
        numbers(piece.text(), told);
        for (String n : told) if (!numbers.contains(n)) out.add("the number " + n + " is not on the sheet");
        Matcher m = WORD.matcher(piece.text());
        while (m.find()) {
            String w = m.group();
            if (!Character.isUpperCase(w.codePointAt(0)) || opensSentence(piece.text(), m.start())) continue;
            if (w.equals("I") || names.contains(key(w)) || !seen.add(key(w))) continue;
            out.add("the name " + w + " is not on the sheet");
        }
        return out;
    }

    /** The judge's pass: one verdict a claim, and every one "supports" at {@link #KEEP} or higher. */
    public static boolean kept(Piece piece, List<Verdict> verdicts) {
        if (piece.claims().isEmpty() || verdicts.size() != piece.claims().size()) return false;
        for (Verdict v : verdicts) if (v.stance() != Stance.SUPPORTS || v.confidence() < KEEP) return false;
        return true;
    }

    private static void numbers(String text, Set<String> into) {
        Matcher m = NUMBER.matcher(text);
        while (m.find()) into.add(m.group().replaceFirst("^0+(?=\\d)", ""));
    }

    private static void words(String text, Set<String> into) {
        Matcher m = WORD.matcher(text);
        while (m.find()) into.add(key(m.group()));
    }

    /** A name word as compared: lower case, without a possessive. */
    private static String key(String word) {
        String w = word.toLowerCase(Locale.ROOT);
        if (w.endsWith("'s") || w.endsWith("’s")) w = w.substring(0, w.length() - 2);
        return w;
    }

    /** True when nothing but space, quotes or brackets lies between this word and the text's start or a full stop. */
    private static boolean opensSentence(String text, int at) {
        for (int i = at - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (c == '.' || c == '!' || c == '?' || c == ':' || c == '\n') return true;
            if (Character.isLetterOrDigit(c) || c == ',' || c == ';') return false;
        }
        return true;
    }
}
