package com.cybersicilian.exile.rules.hints;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Every loaded first-steps hint, grouped by trigger. A hint that names another in {@code replaces} drops that one,
 * so a later mod can swap a generic line for its own (Frontier's "Iteration 2" stands in for Core's first death).
 */
public final class HintBook {
    private static final Comparator<Hint> ORDER = Comparator.comparingInt(Hint::order).thenComparing(Hint::id);
    private final Map<String, List<Hint>> byTrigger = new LinkedHashMap<>();
    private final Map<String, Hint> byId = new LinkedHashMap<>();
    private final int size;

    public HintBook(Collection<Hint> hints) {
        Set<String> replaced = new HashSet<>();
        for (Hint h : hints) if (h.replaces() != null) replaced.add(h.replaces());
        int n = 0;
        for (Hint h : hints) {
            if (replaced.contains(h.id())) continue;
            byTrigger.computeIfAbsent(h.trigger(), k -> new ArrayList<>()).add(h);
            byId.put(h.id(), h);
            n++;
        }
        byTrigger.values().forEach(l -> l.sort(ORDER));
        size = n;
    }

    /**
     * The cards a thing can call back (Ian, 2026-12-03: "we need some way to bring up tooltips of blocks we're looking
     * at again"): every tooltip hint of these triggers whose match passes {@code matches}, seen or not, in order. A hint
     * with no match is about no thing in particular, so it is left out.
     */
    public List<Hint> cards(Collection<String> triggers, Predicate<String> matches) {
        List<Hint> out = new ArrayList<>();
        for (String t : triggers) {
            for (Hint h : byTrigger.getOrDefault(t, List.of())) {
                if (h.tooltip() && h.match() != null && anyOf(h.match(), matches)) out.add(h);
            }
        }
        out.sort(ORDER);
        return out;
    }

    public static HintBook empty() { return new HintBook(List.of()); }

    /** The hint with this id, or null (unknown, or replaced by another mod's line). */
    public Hint byId(String id) { return byId.get(id); }

    public int size() { return size; }

    /** Whether any hint listens for this trigger, so callers can skip work. */
    public boolean listens(String trigger) { return byTrigger.containsKey(trigger); }

    /**
     * The hints this trigger fires for a player who has seen {@code seen}: unseen, and whose match is empty or
     * passes {@code matches} (given the hint's match pattern). In order.
     */
    public List<Hint> fired(String trigger, Set<String> seen, Predicate<String> matches) {
        List<Hint> out = new ArrayList<>();
        for (Hint h : byTrigger.getOrDefault(trigger, List.of())) {
            if (seen.contains(h.id())) continue;
            if (h.match() == null || anyOf(h.match(), matches)) out.add(h);
        }
        return out;
    }

    /** A match may list alternatives separated by {@code |}; any one passing is enough. */
    static boolean anyOf(String match, Predicate<String> matches) {
        for (String alt : match.split("\\|")) {
            String a = alt.trim();
            if (!a.isEmpty() && matches.test(a)) return true;
        }
        return false;
    }

    /**
     * Whether a plain pattern (an exact id, or a glob where {@code *} stands for any run of characters) matches
     * the value. Tags ({@code #...}) are not handled here; the game side resolves them.
     */
    public static boolean glob(String pattern, String value) {
        if (value == null) return false;
        if (pattern.indexOf('*') < 0) return pattern.equals(value);
        String[] parts = pattern.split("\\*", -1);
        int at = 0;
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (i == 0) {
                if (!value.startsWith(p)) return false;
                at = p.length();
            } else if (i == parts.length - 1) {
                return value.length() - p.length() >= at && value.endsWith(p);
            } else {
                int found = value.indexOf(p, at);
                if (found < 0) return false;
                at = found + p.length();
            }
        }
        return true;
    }
}
