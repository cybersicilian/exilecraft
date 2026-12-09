package com.cybersicilian.exile_legends.chronicle;

import java.util.Map;
import com.cybersicilian.exile.rules.calendar.CalendarDate;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;

/**
 * Turns an entry into a line in the lore voice: "On the 9th of Haying, year 62 of the Fall, Mara of Saltmarsh fell to
 * the Tolling Ring near Copper Ridge." Dates are the calendar's (docs/calendar.md, {@link Reckonings#FALL}); years
 * before the Fall are told by season only. Templates are data (data/exile_legends/legends/chronicle/*.json), keyed by
 * kind, with {@code {name}} placeholders filled from the entry's args. An unknown placeholder is left as written so a
 * missing arg shows up in testing instead of vanishing.
 */
public final class ChronicleText {
    private static final Reckoning R = Reckonings.FALL;

    private ChronicleText() {}

    /** The season's id ("spring") on a calendar day. */
    public static String season(long dated) {
        return R.season(dated).id();
    }

    /** The year of the Fall a calendar day is in (0 and below are before the Fall). */
    public static long year(long dated) {
        return R.date(dated).year();
    }

    /** A season mid-sentence: "the spring of year 62 of the Fall", "the spring, 212 years before the Fall". */
    public static String seasonOf(long dated) {
        long year = year(dated);
        return "the " + season(dated) + (year >= 0 ? " of " : ", ") + R.yearName(year);
    }

    /** "On the 9th of Haying, year 62 of the Fall"; before the Fall, "In the spring, 212 years before the Fall". */
    public static String when(long dated) {
        CalendarDate d = R.date(dated);
        if (!d.beforeEra()) return "On " + R.format(dated);
        return "In the " + season(dated) + (d.yearsBefore() == 1 ? " of " : ", ") + R.yearName(d.year());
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
        return when(e.dated()) + ", " + body;
    }
}
