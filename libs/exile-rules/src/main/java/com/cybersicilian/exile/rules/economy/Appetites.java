package com.cybersicilian.exile.rules.economy;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The table of baskets every appetite is made from (docs/economy.md § Appetites). A basket belongs to a trait a person
 * may carry: {@code all} (everyone), {@code trade:<id>}, {@code specialist:<id>}, {@code species:<id>},
 * {@code tier:<tier>}, {@code climate:<cold|hot>}, {@code child}. A person's appetite is the sum of the baskets of
 * the traits they carry, times the product of those baskets' scales (a child's basket scales everything by a half).
 *
 * <p>Traits are plain strings, so a new source of taste (a background, a faith, a house) is a new prefix in the data
 * and a line in whatever glue knows the person; nothing here changes.
 */
public final class Appetites {
    /** The trait everyone carries. */
    public static final String ALL = "all";

    /** What carrying {@code trait} adds to a day, and the factor it puts on the whole day (1 for most). */
    public record Basket(String trait, Appetite adds, double scale) {
        public Basket {
            Objects.requireNonNull(trait);
            Objects.requireNonNull(adds);
            if (!(scale >= 0) || !Double.isFinite(scale)) throw new IllegalArgumentException("scale " + scale);
        }

        public Basket(String trait, Appetite adds) {
            this(trait, adds, 1);
        }
    }

    public static final Appetites EMPTY = new Appetites(List.of());

    private final Map<String, Basket> byTrait;

    /** Baskets by trait; a later basket for the same trait adds to the earlier one (several mods may add to one). */
    public Appetites(Collection<Basket> baskets) {
        Map<String, Basket> merged = new LinkedHashMap<>();
        for (Basket b : baskets) {
            merged.merge(b.trait(), b, (old, add) -> new Basket(old.trait(), old.adds().plus(add.adds()),
                    old.scale() * add.scale()));
        }
        this.byTrait = Map.copyOf(merged);
    }

    public Basket basket(String trait) {
        return byTrait.get(trait);
    }

    public Collection<Basket> baskets() {
        return byTrait.values();
    }

    /** This table with {@code more} baskets added on top. */
    public Appetites with(Collection<Basket> more) {
        List<Basket> all = new java.util.ArrayList<>(byTrait.values());
        all.addAll(more);
        return new Appetites(all);
    }

    /** The factor the baskets of {@code traits} put on a whole day (a child's half); 1 when none scales it. */
    public double scale(Collection<String> traits) {
        double scale = 1;
        Basket all = byTrait.get(ALL);
        if (all != null) scale *= all.scale();
        for (String t : new java.util.TreeSet<>(traits)) {
            Basket b = ALL.equals(t) ? null : byTrait.get(t);
            if (b != null) scale *= b.scale();
        }
        return scale;
    }

    /**
     * The appetite of someone carrying {@code traits} ({@link #ALL} is always counted, once). Traits without a basket
     * add nothing, so glue can pass every trait it knows.
     */
    public Appetite of(Collection<String> traits) {
        Appetite sum = Appetite.NONE;
        double scale = 1;
        Basket all = byTrait.get(ALL);
        if (all != null) {
            sum = sum.plus(all.adds());
            scale *= all.scale();
        }
        for (String t : new java.util.TreeSet<>(traits)) {
            if (ALL.equals(t)) continue;
            Basket b = byTrait.get(t);
            if (b == null) continue;
            sum = sum.plus(b.adds());
            scale *= b.scale();
        }
        return sum.scaled(scale);
    }
}
