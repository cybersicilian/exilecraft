package com.cybersicilian.exile.rules.chemistry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * What one thing is made of (#974): a few compounds with rough parts, largest first, and the elements they hold, main
 * first. Every system that asks "what is this made of" reads this (alchemy, pollution, soil, food) instead of keeping
 * its own chemistry table. Pure: {@link MakeupTable} builds them from data.
 *
 * @param parts    compounds with rough parts, largest first; empty when only the elements are known
 * @param elements element symbols, main first: the makeup table's row, then any element its compounds add
 */
public record Makeup(List<Part> parts, List<String> elements) {
    /** Nothing known. */
    public static final Makeup NONE = new Makeup(List.of(), List.of());

    /** An alchemy property a compound carries into whatever holds it. */
    public enum Property {
        RESTORATIVE, STIMULANT, TOXIC, VOLATILE, CATALYTIC, RESONANT;

        public static Optional<Property> named(String s) { return parse(Property.class, s); }
    }

    /** What a compound is, for systems that sort matter: acid or base, fuel, a plant nutrient (N, P, K), a pollutant. */
    public enum Flag {
        ACID, BASE, FUEL, NITROGEN, PHOSPHORUS, POTASSIUM, POLLUTANT;

        public static Optional<Flag> named(String s) { return parse(Flag.class, s); }
    }

    /**
     * One compound.
     *
     * @param id       its data id ("calcium_phosphate")
     * @param name     its plain English name, the fallback for its translation key
     * @param elements its element symbols, main first
     */
    public record Compound(String id, String name, List<String> elements, Set<Property> properties, Set<Flag> flags) {
        public Compound {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("a compound needs an id");
            if (elements == null || elements.isEmpty()) throw new IllegalArgumentException("compound " + id + " has no elements");
            elements = List.copyOf(elements);
            properties = properties.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(properties));
            flags = flags.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(flags));
        }

        public boolean has(Property p) { return properties.contains(p); }

        public boolean has(Flag f) { return flags.contains(f); }
    }

    /** A compound and its rough parts in the whole (a positive whole number; shares come from the sum). */
    public record Part(Compound compound, int parts) {
        public Part {
            if (parts <= 0) throw new IllegalArgumentException(compound.id() + " needs a positive number of parts");
        }
    }

    public Makeup {
        parts = List.copyOf(parts);
        elements = List.copyOf(elements);
    }

    /**
     * A makeup from its compounds and the makeup table's element row ({@code base}, may be empty). Parts sort largest
     * first (ties keep their order); the elements are the row's, then each element its compounds add, in part order.
     */
    public static Makeup of(Collection<Part> parts, List<String> base) {
        List<Part> sorted = new ArrayList<>(parts);
        sorted.sort(Comparator.comparingInt(Part::parts).reversed());
        Set<String> els = new LinkedHashSet<>(base);
        for (Part p : sorted) els.addAll(p.compound().elements());
        return new Makeup(sorted, List.copyOf(els));
    }

    public boolean isEmpty() { return parts.isEmpty() && elements.isEmpty(); }

    public List<Compound> compounds() { return parts.stream().map(Part::compound).toList(); }

    /** Whether any of its compounds carries {@code p}. */
    public boolean has(Property p) {
        for (Part x : parts) if (x.compound().has(p)) return true;
        return false;
    }

    /** Whether any of its compounds is {@code f}. */
    public boolean has(Flag f) {
        for (Part x : parts) if (x.compound().has(f)) return true;
        return false;
    }

    public boolean hasElement(String symbol) { return elements.contains(symbol); }

    /** The parts of the compound {@code id} in it, 0 when it holds none. */
    public int parts(String id) {
        for (Part x : parts) if (x.compound().id().equals(id)) return x.parts();
        return 0;
    }

    /** The share of the whole that is compound {@code id}, 0..1. */
    public double share(String id) {
        int total = 0;
        for (Part x : parts) total += x.parts();
        return total == 0 ? 0 : (double) parts(id) / total;
    }

    /** The share of the whole whose compounds carry {@code p}, 0..1. */
    public double share(Property p) {
        int total = 0, with = 0;
        for (Part x : parts) {
            total += x.parts();
            if (x.compound().has(p)) with += x.parts();
        }
        return total == 0 ? 0 : (double) with / total;
    }

    private static <E extends Enum<E>> Optional<E> parse(Class<E> type, String s) {
        try {
            return Optional.of(Enum.valueOf(type, s.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException | NullPointerException ex) {
            return Optional.empty();
        }
    }
}
