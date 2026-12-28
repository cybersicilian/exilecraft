package com.cybersicilian.exile_core.ui.client;

import java.util.regex.Pattern;

/** Last resort for mod literals, untranslated labels and technical names in tooltips.
 * English names are authored in the language packs for search and contextual wording.
 * These display-only substitutions keep UTF-16 indices valid for wrapping and styles. */
public final class DisplayWords {
    private static final Pattern TERM = Pattern.compile("redstone", Pattern.CASE_INSENSITIVE);
    private static final Pattern ELECTRICAL = Pattern.compile(
            "[ _-](signal|pulse|switch|control|mode|power|programmer|wire|relay|input|output|link|lamp|torch)",
            Pattern.CASE_INSENSITIVE);

    private DisplayWords() {}

    public static String render(String text) {
        // Run on every formatted span. No matcher or copy on the normal path.
        if (text.length() < 8 || (text.indexOf('r') < 0 && text.indexOf('R') < 0)
                || (text.indexOf('d') < 0 && text.indexOf('D') < 0)) return text;
        for (int i = 0; i <= text.length() - 8; i++) {
            if ((text.charAt(i) == 'r' || text.charAt(i) == 'R') && text.regionMatches(true, i, "redstone", 0, 8)) {
                return TERM.matcher(text).replaceAll(m -> {
                    boolean electrical = ELECTRICAL.matcher(text).region(m.end(), text.length()).lookingAt();
                    if (text.startsWith("REDSTONE", m.start())) return electrical ? "ELECTRIC" : "CINNABAR";
                    if (text.charAt(m.start()) == 'R') return electrical ? "Electric" : "Cinnabar";
                    return electrical ? "electric" : "cinnabar";
                });
            }
        }
        return text;
    }
}
