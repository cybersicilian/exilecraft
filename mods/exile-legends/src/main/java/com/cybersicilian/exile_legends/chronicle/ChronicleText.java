package com.cybersicilian.exile_legends.chronicle;

import java.util.Map;

/**
 * Turns an entry into a line in the lore voice: "In the second winter, Mara of Saltmarsh fell to the Tolling Ring
 * near Copper Ridge." Templates are data (data/exile_legends/legends/chronicle_templates.json), keyed by kind, with
 * {@code {name}} placeholders filled from the entry's args. An unknown placeholder is left as written so a missing
 * arg shows up in testing instead of vanishing.
 */
public final class ChronicleText {
    /** Days per season and seasons per year, matching Serene Seasons' default (8-day sub-seasons, 3 per season). */
    public static final int DAYS_PER_SEASON = 24;
    public static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};
    private static final String[] ORDINALS = {"first", "second", "third", "fourth", "fifth", "sixth", "seventh",
            "eighth", "ninth", "tenth"};

    private ChronicleText() {}

    public static String season(long day) {
        return SEASONS[(int) Math.floorMod(Math.floorDiv(day, DAYS_PER_SEASON), 4L)];
    }

    /** 1-based year since the first wake; negative days (the Founding Record) count back as "years before the Wake". */
    public static long year(long day) {
        return Math.floorDiv(day, (long) DAYS_PER_SEASON * 4) + 1;
    }

    /** "In the second winter" for year 2; "Twelve years before the Wake" for the prehistory. */
    public static String when(long day) {
        long y = year(day);
        if (day < 0) {
            long back = -Math.floorDiv(day, (long) DAYS_PER_SEASON * 4);
            return back == 1 ? "The year before the Wake" : back + " years before the Wake";
        }
        String ord = y <= ORDINALS.length ? ORDINALS[(int) y - 1] : y + "th";
        return "In the " + ord + " " + season(day);
    }

    public static String fill(String template, Map<String, String> args) {
        StringBuilder out = new StringBuilder(template.length() + 32);
        int i = 0;
        while (i < template.length()) {
            char c = template.charAt(i);
            int close = c == '{' ? template.indexOf('}', i) : -1;
            if (close > i) {
                String key = template.substring(i + 1, close);
                String v = args.get(key);
                out.append(v != null ? v : template, v != null ? 0 : i, v != null ? v.length() : close + 1);
                i = close + 1;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    /** The full line: when, then the filled template. Falls back to the kind's id if no template is known. */
    public static String render(Chronicle.Entry e, Map<String, String> templates) {
        String t = templates.get(e.kind());
        String body = t != null ? fill(t, e.args()) : e.kind().replace('_', ' ');
        return when(e.day()) + ", " + body;
    }
}
