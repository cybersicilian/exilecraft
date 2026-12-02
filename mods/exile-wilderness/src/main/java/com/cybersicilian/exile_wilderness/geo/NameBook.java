package com.cybersicilian.exile_wilderness.geo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Predicate;

/**
 * The world's register of place names, so no two places share one (Ian, 2026-12-01: "make sure there are no duplicate
 * location names"). Every namer (regions, peaks, lands, rivers and lakes, landform sites, landmarks, towns) claims its
 * name here under an owner key ("region:3,-2,1", "water:812"): the owner's first draw when no other owner holds that
 * name, else its next draw, and so on. A name is held for good once claimed, and the game saves the register with the
 * world (world/places/NameLedger), so a place keeps its name across restarts whatever order places are found in.
 * Names compare without case or spacing. No Minecraft types.
 */
public final class NameBook {
    /** A name and the stem it was built on (empty for a name with no stem: a landmark's title). */
    public record Named(String stem, String name) {
    }

    /** Draws an owner tries before its first draw is set apart with a numeral ("Oak Skerry II"). */
    static final int TRIES = 48;
    private static final String[] NUMERALS = {"II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private final Map<String, String> byOwner = new HashMap<>();
    private final Map<String, String> owners = new HashMap<>();
    private volatile Predicate<String> elsewhere = n -> false;
    private volatile Runnable changed = () -> {
    };

    /**
     * The owner's name: the one it holds, else the first of its draws (roll 0, 1, ...) that nobody else holds. A draw
     * with an empty name (open sea) is returned unclaimed. The draw function must be a pure function of the roll, so
     * a held name finds its stem again by matching the draws.
     */
    public synchronized Named claim(String owner, IntFunction<Named> draw) {
        String held = byOwner.get(owner);
        if (held != null) {
            for (int roll = 0; roll < TRIES; roll++) {
                Named d = draw.apply(roll);
                if (d.name().equals(held)) {
                    return d;
                }
            }
            return new Named(draw.apply(0).stem(), held);
        }
        Named first = draw.apply(0);
        if (first.name().isEmpty()) {
            return first;
        }
        for (int roll = 0; roll < TRIES; roll++) {
            Named d = roll == 0 ? first : draw.apply(roll);
            if (free(d.name(), owner)) {
                return take(owner, d);
            }
        }
        for (int i = 0; ; i++) {
            String suffix = i < NUMERALS.length ? NUMERALS[i] : Integer.toString(i + 2);
            Named d = new Named(first.stem(), first.name() + " " + suffix);
            if (free(d.name(), owner)) {
                return take(owner, d);
            }
        }
    }

    /** Claims a fixed name for an owner (the Boundary Seas), whoever drew it first is moved off by their next draw. */
    public synchronized void reserve(String owner, String name) {
        String k = key(name);
        String had = owners.get(k);
        if (had != null && !had.equals(owner)) {
            byOwner.remove(had);
        }
        String old = byOwner.put(owner, name);
        if (old != null && !key(old).equals(k)) {
            owners.remove(key(old));
        }
        owners.put(k, owner);
    }

    /** Whether nobody but this owner holds the name (and it isn't taken outside the book: a town). */
    public synchronized boolean free(String name, String owner) {
        String had = owners.get(key(name));
        return (had == null || had.equals(owner)) && (had != null || !elsewhere.test(name));
    }

    /** The name an owner holds, or null. */
    public synchronized String held(String owner) {
        return byOwner.get(owner);
    }

    /** Every owner and its name, for saving. */
    public synchronized Map<String, String> entries() {
        return new LinkedHashMap<>(byOwner);
    }

    /** Replaces the register with saved entries (a world loading), keeping only the first owner of each name. */
    public synchronized void load(Map<String, String> saved) {
        byOwner.clear();
        owners.clear();
        saved.forEach((owner, name) -> {
            if (owners.putIfAbsent(key(name), owner) == null) {
                byOwner.put(owner, name);
            }
        });
    }

    /** Names held outside the book that a new claim must not take (the towns another mod keeps). */
    public void takenElsewhere(Predicate<String> taken) {
        elsewhere = taken == null ? n -> false : taken;
    }

    /** Called after every new claim, outside the book's lock order (the game marks its save dirty). */
    public void onChange(Runnable r) {
        changed = r == null ? () -> {
        } : r;
    }

    public synchronized int size() {
        return byOwner.size();
    }

    private Named take(String owner, Named d) {
        byOwner.put(owner, d.name());
        owners.put(key(d.name()), owner);
        changed.run();
        return d;
    }

    /** How names compare: case, spacing and hyphens aside. */
    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[\\s\\-]+", " ").trim();
    }
}
