package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * What a look tells a character (docs/look-at-panel.md). The look-at panel is built from lines, each written by a
 * provider with an id ("minecraft:entity_health"); every line is always shown, shown only in Creative, or read by any one
 * of a few skills at a level. A line id takes its own entry first, then its namespace's ({@code "ae2:*"}), then the
 * catch-all ({@code "*"}); an id no entry covers is always shown.
 *
 * <p>{@link #known} says which entries a character reads: a skill line is read when any one of its needs is met, after
 * {@code ease} (a fraction, Observation's bonus) comes off every level, or when the {@code all} need is met (Observation
 * 99 reads every skill line). The game decides Creative itself: there everything shows.
 */
public final class LookAtRules {
    /** How an entry's line shows. */
    public enum Show { ALWAYS, CREATIVE, SKILL }

    /** A skill at a level, written {@code "hunting 10"}. */
    public record Need(String skill, int level) {
        public Need {
            if (skill == null || skill.isBlank()) throw new IllegalArgumentException("a need names no skill");
            if (level < 0) throw new IllegalArgumentException("a need below level 0: " + skill);
        }

        public static Need parse(String text) {
            String[] parts = text.trim().split("\\s+");
            if (parts.length != 2) throw new IllegalArgumentException("a need is \"skill level\": " + text);
            return new Need(parts[0].toLowerCase(Locale.ROOT), Integer.parseInt(parts[1]));
        }

        /** The level this need asks for once {@code ease} comes off it; never below 1 while it asks for any. */
        public int eased(double ease) {
            if (level == 0) return 0;
            double off = Math.max(0, Math.min(1, ease));
            return Math.max(1, (int) Math.ceil(level * (1 - off)));
        }
    }

    /**
     * An entry: the line id or pattern it covers, how it shows, the needs that read it (the first names the skill whose
     * icon stands beside an unread line), and the icon an unread line keeps ({@code "item:<id>"} or
     * {@code "sprite:<id>"}), or null.
     */
    public record Line(String pattern, Show show, List<Need> needs, String icon) {
        public Line {
            needs = List.copyOf(needs);
            if (show == Show.SKILL && needs.isEmpty()) throw new IllegalArgumentException("a skill line with no need: " + pattern);
        }

        /** The skill named first, whose icon an unread line shows; null for a line no skill reads. */
        public String firstSkill() { return needs.isEmpty() ? null : needs.get(0).skill(); }
    }

    private final List<Line> lines;
    private final Need all;
    private final Map<String, Integer> exact = new HashMap<>(), namespaces = new HashMap<>();
    private final int any;

    /** {@code all}, when not null, reads every skill line. A pattern listed twice is an error. */
    public LookAtRules(List<Line> lines, Need all) {
        this.lines = List.copyOf(lines);
        this.all = all;
        int catchAll = -1;
        for (int i = 0; i < this.lines.size(); i++) {
            String p = this.lines.get(i).pattern();
            if (p.equals("*")) {
                if (catchAll >= 0) throw new IllegalArgumentException("\"*\" listed twice");
                catchAll = i;
            } else if (p.endsWith(":*")) {
                if (namespaces.put(p.substring(0, p.length() - 2), i) != null) throw new IllegalArgumentException(p + " listed twice");
            } else if (exact.put(p, i) != null) {
                throw new IllegalArgumentException(p + " listed twice");
            }
        }
        this.any = catchAll;
    }

    public List<Line> lines() { return lines; }

    public Line line(int index) { return lines.get(index); }

    /** The entry covering {@code id} ("namespace:path"), or -1 when none does (the line is then always shown). */
    public int match(String id) {
        Integer i = exact.get(id);
        if (i != null) return i;
        int colon = id.indexOf(':');
        if (colon > 0) {
            i = namespaces.get(id.substring(0, colon));
            if (i != null) return i;
        }
        return any;
    }

    /** Every skill a need names, the {@code all} need's included, in the order first named. */
    public Set<String> skills() {
        Set<String> out = new LinkedHashSet<>();
        for (Line l : lines) for (Need n : l.needs()) out.add(n.skill());
        if (all != null) out.add(all.skill());
        return Collections.unmodifiableSet(out);
    }

    /** The entries a character reads, by index, from its level in each skill and the fraction off every need. */
    public BitSet known(ToIntFunction<String> level, double ease) {
        BitSet out = new BitSet(lines.size());
        boolean everything = all != null && level.applyAsInt(all.skill()) >= all.eased(ease);
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            boolean read = switch (l.show()) {
                case ALWAYS -> true;
                case CREATIVE -> false;
                case SKILL -> everything || l.needs().stream().anyMatch(n -> level.applyAsInt(n.skill()) >= n.eased(ease));
            };
            if (read) out.set(i);
        }
        return out;
    }

    /** Every entry, as Creative sees them. */
    public BitSet everything() {
        BitSet out = new BitSet(lines.size());
        out.set(0, lines.size());
        return out;
    }

    /** Builds the table from its three lists: always-shown patterns, Creative-only patterns, then the skill lines. */
    public static LookAtRules of(List<String> always, List<String> creative, List<Line> skillLines, Need all) {
        List<Line> out = new ArrayList<>();
        for (String p : always) out.add(new Line(p, Show.ALWAYS, List.of(), null));
        for (String p : creative) out.add(new Line(p, Show.CREATIVE, List.of(), null));
        out.addAll(skillLines);
        return new LookAtRules(out, all);
    }
}
