package com.cybersicilian.exile.rules;

import java.util.regex.Pattern;

/**
 * Tells a card's sentences from its figures and names, so a card can show the one at rest and keep the other for when
 * it is asked for. It reads any mod's line: no list of items or keys.
 */
public final class Prose {
    /** A line of this many words is a sentence, unless it is a figure's. */
    public static final int SENTENCE = 6;
    /** A line with a figure may run to this many words ("Hits have a 10% chance to inflict Bleeding"). */
    public static final int FIGURE = 8;

    private static final Pattern CODE = Pattern.compile("§."), DIGIT = Pattern.compile("\\d");

    private Prose() {}

    /**
     * Whether the line is prose.
     *
     * @param after whether the line before it was: a lower-case line then goes on with that one's sentence
     */
    public static boolean is(String line, boolean after) {
        String text = CODE.matcher(line).replaceAll("").strip();
        if (text.isEmpty()) return false;
        if (after && Character.isLowerCase(text.charAt(0))) return true;
        int words = text.split("\\s+").length;
        if (DIGIT.matcher(text).find() && words <= FIGURE) return false;
        char end = text.charAt(text.length() - 1);
        return words >= SENTENCE || words >= 4 && (end == '.' || end == '!' || end == '?');
    }
}
