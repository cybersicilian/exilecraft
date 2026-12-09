package com.cybersicilian.exile.rules.sense;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How exactly you read a figure, by your Precision skill (Ian, 2026-12-03: "The higher your precision skill, the more
 * precise of numbers you'll read in the UI. At low levels, it'll say 'ish'."; docs/progression/skills-niche-13.md).
 * Pure rules, beside {@link Fidelity}: a card or page asks these with the level and draws what they say.
 *
 * <p>Below {@link #BALLPARK} a figure keeps one significant figure and says "ish" (137 reads "100ish"); from it two
 * ("140ish"); from {@link #DEAD_ON} it reads exactly as written. {@link #FINE_PRINT} shows the wear a card hides, and
 * {@link #SPLITTING_HAIRS} puts each gear difference as a share beside its figure. Rounding is plain rounding, never a
 * roll, so a figure never flickers and the same thing always reads the same.
 *
 * <p>What a figure is in a line of text: a run of digits, with its sign, thousands commas, decimals and any unit of up
 * to three letters stuck to it ("1.5s" reads "2s-ish"), that is not part of a word ("Mk2"), an ordinal ("3rd"), a
 * clock or date ("12:30"), an id ("#4") or a name's number (the word before it is one of {@link #NAMES}: "Tier 3",
 * "Act 2", "Level 45").
 */
public final class Figures {
    /** Precision's fixed unlocks. */
    public static final int BALLPARK = 20, DEAD_ON = 45, FINE_PRINT = 70, SPLITTING_HAIRS = 99;
    /** What a figure read short of {@link #DEAD_ON} says after it. */
    public static final String ISH = "ish";
    /** Words that make the number after them part of a name, read as written at every level. */
    public static final Set<String> NAMES = Set.of("act", "tier", "level", "lv", "lvl", "mark", "mk", "no", "rank",
            "grade", "stage", "phase", "chapter", "part", "wave", "floor", "year", "day", "page", "slot", "row");

    private static final Pattern FIGURE = Pattern.compile(
            "(?<![\\p{L}\\d.,:#_])([+\\-\u2212]?)(\\d{1,3}(?:,\\d{3})+|\\d+)(\\.\\d+)?"
            + "(?!(?:st|nd|rd|th)\\b)(\\p{L}{1,3})?(?![\\d:\\p{L}]|[.,]\\d)");
    private static final Pattern LAST_WORD = Pattern.compile("(\\p{L}+)\\.?\\s*$");

    private Figures() {}

    /** Significant figures a figure keeps at this level, or 0 for exactly as written. */
    public static int kept(int precision) {
        return precision >= DEAD_ON ? 0 : precision >= BALLPARK ? 2 : 1;
    }

    /** Whether figures read exactly as written. */
    public static boolean exact(int precision) { return precision >= DEAD_ON; }

    /** Whether cards show how much wear a tool or piece of gear has left. */
    public static boolean showsWear(int precision) { return precision >= FINE_PRINT; }

    /** Whether a gear comparison shows each difference as a share too. */
    public static boolean showsShare(int precision) { return precision >= SPLITTING_HAIRS; }

    /**
     * One figure as read: {@code value} to at most {@code decimals} places (none trailing past what rounding keeps),
     * with thousands commas when {@code grouped}, then rounded to the level's significant figures and marked "ish"
     * below {@link #DEAD_ON}.
     */
    public static String read(double value, int decimals, boolean grouped, int precision) {
        if (!Double.isFinite(value)) return String.valueOf(value);
        BigDecimal v = BigDecimal.valueOf(value).setScale(Math.max(0, decimals), RoundingMode.HALF_UP);
        int keep = kept(precision);
        if (keep == 0) return write(v, grouped);
        return write(rounded(v, keep), grouped) + ISH;
    }

    /** Every figure in a line of text as read at this level; the line itself when they read exactly. */
    public static String line(String text, int precision) {
        int keep = kept(precision);
        if (keep == 0 || text == null || text.isEmpty()) return text;
        Matcher m = FIGURE.matcher(text);
        StringBuilder out = null;
        int from = 0;
        while (m.find()) {
            if (named(text, m.start())) continue;
            String digits = m.group(2);
            String fraction = m.group(3) == null ? "" : m.group(3);
            BigDecimal v = new BigDecimal(digits.replace(",", "") + fraction);
            if (out == null) out = new StringBuilder(text.length() + 8);
            String unit = m.group(4);
            out.append(text, from, m.start()).append(m.group(1)).append(write(rounded(v, keep), digits.contains(",")))
                    .append(unit == null ? ISH : unit + "-" + ISH);
            from = m.end();
        }
        if (out == null) return text;
        return out.append(text, from, text.length()).toString();
    }

    /** Whether a line of text has a figure in it that Precision governs. */
    public static boolean hasFigure(String text) {
        if (text == null) return false;
        Matcher m = FIGURE.matcher(text);
        while (m.find()) if (!named(text, m.start())) return true;
        return false;
    }

    /** A difference as a share of what it is measured against, signed and whole ("+25%"); empty against nothing. */
    public static String share(double more, double against) {
        if (against == 0 || !Double.isFinite(more / against)) return "";
        long pct = Math.round(more / Math.abs(against) * 100);
        return (pct > 0 ? "+" : "") + pct + "%";
    }

    /** Rounded to {@code keep} significant figures, never to more decimals than it had. */
    private static BigDecimal rounded(BigDecimal v, int keep) {
        if (v.signum() == 0) return v;
        BigDecimal r = v.round(new MathContext(keep, RoundingMode.HALF_UP));
        return r.setScale(Math.max(0, Math.min(r.scale(), v.scale())), RoundingMode.HALF_UP);
    }

    private static String write(BigDecimal v, boolean grouped) {
        BigDecimal plain = v.scale() > 0 ? v.stripTrailingZeros() : v;
        int scale = Math.max(0, plain.scale());
        if (!grouped) return plain.setScale(scale, RoundingMode.HALF_UP).toPlainString();
        return String.format(Locale.ROOT, "%,." + scale + "f", plain);
    }

    private static boolean named(String text, int start) {
        Matcher w = LAST_WORD.matcher(text.substring(Math.max(0, start - 16), start));
        return w.find() && NAMES.contains(w.group(1).toLowerCase(Locale.ROOT));
    }
}
