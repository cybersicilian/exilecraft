package com.cybersicilian.exile.rules.hints;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

/** Public clues with stable keys. Draw without replacement, weighting only the order of a pass. */
public final class DiscoveryDeck {
    public record Lead(String key, List<String> introductions, List<String> evidence, String text) {
        public int weight(Predicate<String> introduced, Predicate<String> discovered) {
            for (String signal : evidence) if (discovered.test(signal)) return 1;
            for (String hint : introductions) if (introduced.test(hint)) return 2;
            return 4;
        }
    }

    /** Four tab-separated columns. Missing or malformed rows must never break a loading screen. */
    public static List<Lead> parse(List<String> rows) {
        Map<String, Lead> leads = new LinkedHashMap<>();
        for (String row : rows) {
            String[] fields = row.split("\t", 4);
            if (fields.length != 4 || fields[0].isBlank() || fields[0].length() > 64 || fields[3].isBlank()) continue;
            leads.putIfAbsent(fields[0], new Lead(fields[0], ids(fields[1]), ids(fields[2]), fields[3]));
        }
        return List.copyOf(leads.values());
    }

    private static List<String> ids(String field) {
        return field.isBlank() ? List.of() : List.of(field.split(" "));
    }

    /** Represent each priority by that many copies of its public key. */
    public static List<String> tickets(List<Lead> leads, Predicate<String> introduced, Predicate<String> discovered) {
        List<String> out = new ArrayList<>();
        for (Lead lead : leads) {
            out.addAll(Collections.nCopies(lead.weight(introduced, discovered), lead.key()));
        }
        return List.copyOf(out);
    }

    private final Map<String, String> text = new LinkedHashMap<>();
    private final Random random;
    private final Set<String> shown = new HashSet<>();
    private final List<String> remaining = new ArrayList<>();
    private List<String> tickets = List.of();
    private String previous;

    public DiscoveryDeck(List<Lead> leads, Random random) {
        for (Lead lead : leads) text.put(lead.key(), lead.text());
        this.random = random;
    }

    /** Preserve the current pass on progress updates. A new character gets their own full pass. */
    public void update(List<String> weights, boolean newCharacter) {
        if (!newCharacter && tickets.equals(weights)) return;
        tickets = List.copyOf(weights);
        remaining.clear();
        if (newCharacter) shown.clear();
    }

    public String next() {
        if (text.isEmpty()) return "";
        if (remaining.isEmpty()) {
            if (shown.size() == text.size()) shown.clear();
            // Shuffle tickets and retain each key's first appearance. The first draw is proportional
            // to weight, then all tickets for that clue are gone until the whole deck has been read.
            List<String> pool = new ArrayList<>();
            for (String key : text.keySet()) {
                if (shown.contains(key)) continue;
                int count = Collections.frequency(tickets, key);
                // New topics and malformed priorities get the same weight as unseen ones.
                pool.addAll(Collections.nCopies(count == 1 || count == 2 ? count : 4, key));
            }
            Collections.shuffle(pool, random);
            remaining.addAll(new LinkedHashSet<>(pool));
            if (remaining.size() > 1 && remaining.getFirst().equals(previous)) Collections.swap(remaining, 0, 1);
        }
        previous = remaining.removeFirst();
        shown.add(previous);
        return text.get(previous);
    }
}
