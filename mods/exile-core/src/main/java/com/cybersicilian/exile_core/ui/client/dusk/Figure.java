package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;

/** A card's line with a figure in it: the line with its numbers blanked, and the last of them ("120 / 250" is 250). */
record Figure(String line, double value) {
    private static final Pattern NUMBER = Pattern.compile("[-+]?\\d+(?:,\\d{3})*(?:\\.\\d+)?");

    @Nullable
    static Figure of(String text) {
        Matcher m = NUMBER.matcher(text);
        String last = null;
        while (m.find()) last = m.group();
        return last == null ? null : new Figure(NUMBER.matcher(text).replaceAll("#"), Double.parseDouble(last.replace(",", "")));
    }

    boolean smallerIsBetter(Set<String> words) {
        String low = line.toLowerCase(Locale.ROOT);
        return words.stream().anyMatch(low::contains);
    }

    /** At most two decimals, none trailing. */
    static String format(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        return s.replaceAll("\\.?0+$", "");
    }
}
