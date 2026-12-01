package com.cybersicilian.exile.rules.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * One town's squads (Exile Command, #1049; docs/invasions-and-command.md § "From Villager Recruits"): numbered 1 to 9,
 * each with a name, its members' ids and, once a commander sets one, its supply crate (a packed block position). The
 * town keeps them, so every commander of the town shares them and they outlive the view; members stay members while
 * they are away or unloaded. A unit is in one squad at most: joining one leaves any other. A squad that loses its
 * last member stays, with its name and crate, until it is disbanded or refilled.
 */
public final class Squads {
    public static final int FIRST = 1, LAST = 9;
    /** Longest name a squad keeps. */
    public static final int MAX_NAME = 24;

    /** A squad: its number (the key that selects it), name, members in joining order, and supply crate if set. */
    public record Squad(int number, String name, List<UUID> members, OptionalLong supply) {
        public Squad {
            members = List.copyOf(members);
        }

        /** A new squad's name until it is renamed: "Squad 3". */
        public static String defaultName(int number) {
            return "Squad " + number;
        }

        Squad with(List<UUID> m) {
            return new Squad(number, name, m, supply);
        }
    }

    private final TreeMap<Integer, Squad> squads = new TreeMap<>();

    public static boolean valid(int number) {
        return number >= FIRST && number <= LAST;
    }

    public Optional<Squad> get(int number) {
        return Optional.ofNullable(squads.get(number));
    }

    /** Every squad, by number. */
    public Collection<Squad> all() {
        return List.copyOf(squads.values());
    }

    public boolean isEmpty() {
        return squads.isEmpty();
    }

    /** The squad {@code member} is in, if any. */
    public Optional<Squad> of(UUID member) {
        for (Squad s : squads.values()) if (s.members.contains(member)) return Optional.of(s);
        return Optional.empty();
    }

    /** Puts a squad back as it was saved (name trimmed, members out of any squad they were in first). */
    public void restore(Squad s) {
        if (!valid(s.number)) return;
        s.members.forEach(this::leave);
        squads.put(s.number, new Squad(s.number, clean(s.name, s.number), dedupe(s.members), s.supply));
    }

    /**
     * Ctrl and a digit: makes squad {@code number}, or refills it. The members the commander can {@code see} become
     * exactly {@code selected}; members out of their sight stay, since nobody could have left them out. Each selected
     * unit leaves any other squad. Returns the squad, or empty for a bad number or nothing to make it from.
     */
    public Optional<Squad> assign(int number, List<UUID> selected, Predicate<UUID> sees) {
        if (!valid(number)) return Optional.empty();
        Squad old = squads.get(number);
        if (old == null && selected.isEmpty()) return Optional.empty();
        List<UUID> members = new ArrayList<>();
        if (old != null) for (UUID m : old.members) if (!sees.test(m) && !selected.contains(m)) members.add(m);
        for (UUID m : selected) {
            leave(m);
            members.add(m);
        }
        Squad s = old == null ? new Squad(number, Squad.defaultName(number), dedupe(members), OptionalLong.empty())
                : old.with(dedupe(members));
        squads.put(number, s);
        return Optional.of(s);
    }

    /** Renames a squad; a blank name gives it back its default. False when there is no such squad. */
    public boolean rename(int number, String name) {
        Squad s = squads.get(number);
        if (s == null) return false;
        squads.put(number, new Squad(number, clean(name, number), s.members, s.supply));
        return true;
    }

    /**
     * Splits a squad: every second member (the 2nd, 4th, …) leaves it for a new squad under the first free number,
     * named after the old one ("Vanguard 2") and drawing on the same crate. Empty when it has fewer than two members
     * or all nine numbers are taken.
     */
    public Optional<Squad> split(int number) {
        Squad s = squads.get(number);
        if (s == null || s.members.size() < 2) return Optional.empty();
        OptionalLong free = free();
        if (free.isEmpty()) return Optional.empty();
        int n = (int) free.getAsLong();
        List<UUID> stay = new ArrayList<>(), go = new ArrayList<>();
        for (int i = 0; i < s.members.size(); i++) (i % 2 == 0 ? stay : go).add(s.members.get(i));
        squads.put(number, s.with(stay));
        Squad out = new Squad(n, clean(s.name + " " + n, n), go, s.supply);
        squads.put(n, out);
        return Optional.of(out);
    }

    /**
     * Merges squad {@code from} into squad {@code into}: its members join after the others, and {@code from} is
     * gone. {@code into} keeps its name and crate, or takes {@code from}'s crate when it has none.
     */
    public boolean merge(int from, int into) {
        Squad a = squads.get(from), b = squads.get(into);
        if (a == null || b == null || from == into) return false;
        List<UUID> members = new ArrayList<>(b.members);
        members.addAll(a.members);
        squads.remove(from);
        squads.put(into, new Squad(into, b.name, dedupe(members), b.supply.isPresent() ? b.supply : a.supply));
        return true;
    }

    /** Disbands a squad: its members go back to costing nothing. Returns it, or empty if there was none. */
    public Optional<Squad> disband(int number) {
        return Optional.ofNullable(squads.remove(number));
    }

    /** Sets (or, with an empty value, clears) the squad's supply crate. False when there is no such squad. */
    public boolean supply(int number, OptionalLong crate) {
        Squad s = squads.get(number);
        if (s == null) return false;
        squads.put(number, new Squad(number, s.name, s.members, crate));
        return true;
    }

    /** Takes a unit out of its squad (it left, died or was discharged). True when it was in one. */
    public boolean leave(UUID member) {
        for (Squad s : List.copyOf(squads.values())) {
            if (!s.members.contains(member)) continue;
            List<UUID> rest = new ArrayList<>(s.members);
            rest.remove(member);
            squads.put(s.number, s.with(rest));
            return true;
        }
        return false;
    }

    /** Every member of every squad. */
    public Set<UUID> members() {
        Set<UUID> out = new LinkedHashSet<>();
        for (Squad s : squads.values()) out.addAll(s.members);
        return out;
    }

    private OptionalLong free() {
        for (int n = FIRST; n <= LAST; n++) if (!squads.containsKey(n)) return OptionalLong.of(n);
        return OptionalLong.empty();
    }

    private static String clean(String name, int number) {
        String t = name == null ? "" : name.strip();
        if (t.isEmpty()) return Squad.defaultName(number);
        return t.length() > MAX_NAME ? t.substring(0, MAX_NAME).strip() : t;
    }

    private static List<UUID> dedupe(List<UUID> members) {
        return List.copyOf(new LinkedHashSet<>(members));
    }
}
