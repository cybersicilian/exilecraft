package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * When a fish bites, as the Ledger's Tide Reader shows it (#350, Deepwater node "the Ledger shows the best hours to
 * fish"). Tide gives a fish's hours as ranges of day ticks (0 is 06:00, 6000 noon, 18000 midnight, 24000 the next
 * 06:00); this turns them into clock hours, joining ranges that touch, across midnight and across the 06:00 wrap.
 */
public final class FishingHours {
    public static final int DAY = 24000;

    /** A span of day ticks, {@code from} inclusive to {@code to} exclusive, within one day. */
    public record Span(int from, int to) {}

    private FishingHours() {}

    /** The clock hour (0 to 23) a day tick falls in. */
    public static int clockHour(int tick) {
        return Math.floorMod(Math.floorDiv(tick, 1000) + 6, 24);
    }

    /** Joins spans that overlap or touch, including one that ends at the day's end with one that starts at 0. */
    public static List<Span> join(List<Span> spans) {
        List<Span> sorted = new ArrayList<>(spans);
        sorted.removeIf(s -> s.to() <= s.from());
        sorted.sort(Comparator.comparingInt(Span::from));
        List<Span> out = new ArrayList<>();
        for (Span s : sorted) {
            Span last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && s.from() <= last.to()) out.set(out.size() - 1, new Span(last.from(), Math.max(last.to(), s.to())));
            else out.add(s);
        }
        if (out.size() > 1 && out.get(0).from() == 0 && out.get(out.size() - 1).to() >= DAY) {
            Span head = out.remove(0), tail = out.remove(out.size() - 1);
            out.add(new Span(tail.from(), DAY + head.to()));   // runs past the day's end: from tail.from to head.to
        }
        return out;
    }

    /** The spans as clock text, e.g. "18:00-05:00"; empty when the fish bites at any hour. */
    public static String clock(List<Span> spans) {
        List<Span> joined = join(spans);
        if (joined.isEmpty() || joined.size() == 1 && joined.get(0).to() - joined.get(0).from() >= DAY) return "";
        List<String> parts = new ArrayList<>();
        for (Span s : joined) parts.add(String.format(java.util.Locale.ROOT, "%02d:00-%02d:00", clockHour(s.from()), clockHour(s.to())));
        return String.join(", ", parts);
    }
}
