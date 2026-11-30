package com.cybersicilian.exile.rules;

import java.util.Locale;
import java.util.Optional;

/**
 * The one heat ladder that runs through every fire in the pack (design doc, Materials tab, "Heat"; the rows of
 * {@code exile_core/exile/materials/materials.json} "heat_ladder"). Each rung is a gate as much as a cost: a material
 * melts only at its rung or above. {@link #celsius()} is the temperature a piece of metal held in that fire climbs
 * towards, which is what forging reads; melting reads the rung itself.
 */
public enum HeatLevel {
    /** Wood, charcoal, coal. Act 0. */
    FIRE(1100),
    /** Coke, lava. Act 1. Create's Heated. */
    HOT(1400),
    /** A blaze in the burner, blaze powder. Act 4. Create's Superheated. */
    BLAZING(1700),
    /** Pyrrhium, fuel-free. Act 10. */
    STARFIRE(2200);

    private final double celsius;

    HeatLevel(double celsius) {
        this.celsius = celsius;
    }

    public double celsius() {
        return celsius;
    }

    /** Whether this fire reaches {@code needed}. */
    public boolean reaches(HeatLevel needed) {
        return compareTo(needed) >= 0;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** By id ({@code "fire"}) or by the materials table's display name ({@code "Fire"}). */
    public static Optional<HeatLevel> byId(String id) {
        for (HeatLevel level : values()) {
            if (level.id().equalsIgnoreCase(id)) {
                return Optional.of(level);
            }
        }
        return Optional.empty();
    }
}
