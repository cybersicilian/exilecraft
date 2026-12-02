package com.cybersicilian.exile_legends.chronicle;

import com.cybersicilian.exile.rules.annals.Event;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The world's record of what happened: an append-only list of {@link Entry}s, newest last. No Minecraft types; the
 * world glue saves it with the overworld and every Legends feature writes into it (Living world tab, idea 1).
 *
 * <p>Major entries (a boss falls, a town is founded, a named person dies) are always kept. Minor entries (a traveler
 * arrives, a meal is remembered) are capped at {@link #MINOR_CAP}, oldest dropped first, so the save stays small on
 * a long-running server.
 */
public final class Chronicle {
    public static final int MINOR_CAP = 2000;

    /**
     * One event. {@code day} is the world day it happened on (what Legends' rules compare); {@code dated} is its day
     * on the calendar (docs/calendar.md), which its line is written with. The two part when the seasons wait on an empty
     * server. Before the Wake they are the same number. {@code args} fill the template named by {@code kind};
     * {@code people} are the UUIDs it concerns.
     */
    public record Entry(long id, long day, long dated, String kind, String dimension, int x, int y, int z,
                        Map<String, String> args, List<UUID> people, boolean major) implements Event {
        public Entry {
            args = Map.copyOf(args);
            people = List.copyOf(people);
        }

        public double distanceSq(String dim, int px, int pz) {
            if (!dimension.equals(dim)) return Double.MAX_VALUE;
            double dx = x - px, dz = z - pz;
            return dx * dx + dz * dz;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private long nextId = 1;
    private int minors;

    /** Records an event dated by its world day (the two agree: tests, and anything before the Wake). */
    public Entry record(long day, String kind, String dimension, int x, int y, int z,
                        Map<String, String> args, List<UUID> people, boolean major) {
        return record(day, day, kind, dimension, x, y, z, args, people, major);
    }

    /** Records an event on a world day and a calendar day, and returns it. */
    public Entry record(long day, long dated, String kind, String dimension, int x, int y, int z,
                        Map<String, String> args, List<UUID> people, boolean major) {
        Entry e = new Entry(nextId++, day, dated, kind, dimension, x, y, z, args, people, major);
        entries.add(e);
        if (!major) {
            minors++;
            trim();
        }
        return e;
    }

    /** Restores a saved entry as it was (load path); keeps ids increasing. */
    public void restore(Entry e) {
        entries.add(e);
        if (!e.major()) minors++;
        nextId = Math.max(nextId, e.id() + 1);
    }

    private void trim() {
        if (minors <= MINOR_CAP) return;
        for (int i = 0; i < entries.size() && minors > MINOR_CAP; i++) {
            if (!entries.get(i).major()) {
                entries.remove(i--);
                minors--;
            }
        }
    }

    public List<Entry> all() {
        return Collections.unmodifiableList(entries);
    }

    public int size() {
        return entries.size();
    }

    public java.util.Optional<Entry> byId(long id) {
        for (Entry e : entries) if (e.id() == id) return java.util.Optional.of(e);
        return java.util.Optional.empty();
    }

    /** Entries matching the filter, newest first, one page of {@code size} starting at page 0. */
    public List<Entry> page(Predicate<Entry> filter, int page, int size) {
        List<Entry> out = new ArrayList<>();
        int skip = page * size;
        for (int i = entries.size() - 1; i >= 0 && out.size() < size; i--) {
            Entry e = entries.get(i);
            if (!filter.test(e)) continue;
            if (skip-- > 0) continue;
            out.add(e);
        }
        return out;
    }

    /** Entries within {@code radius} blocks of a place, nearest first (what a memorial carver may choose from). */
    public List<Entry> near(String dimension, int x, int z, int radius, int limit) {
        double r2 = (double) radius * radius;
        return entries.stream()
                .filter(e -> e.distanceSq(dimension, x, z) <= r2)
                .sorted(Comparator.comparingDouble((Entry e) -> e.distanceSq(dimension, x, z))
                        .thenComparing(Comparator.comparingLong(Entry::id).reversed()))
                .limit(limit)
                .toList();
    }

    public static Predicate<Entry> about(UUID person) {
        return e -> e.people().contains(person);
    }

    public static Predicate<Entry> ofKind(String kind) {
        return e -> e.kind().equals(kind);
    }

    /** True once any entry of this kind exists (for "firsts": the first bronze, the first train). */
    public boolean hasKind(String kind) {
        for (Entry e : entries) if (e.kind().equals(kind)) return true;
        return false;
    }
}
