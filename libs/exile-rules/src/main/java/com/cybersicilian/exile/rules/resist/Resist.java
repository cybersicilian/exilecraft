package com.cybersicilian.exile.rules.resist;

import com.cybersicilian.exile.rules.body.Sickness;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * What worn things can resist (docs/resistances.md). Each is a danger the game has: an element's damage, or a place
 * that harms whoever stays in it. A place's dose is one sickness's.
 */
public enum Resist {
    FIRE, COLD, LIGHTNING, POISON, ACID, DECAY,
    ARCANE(Sickness.RESONANCE_SICKNESS), AIR(Sickness.LUNG_SICKNESS), RADIATION(Sickness.RADIATION_SICKNESS),
    PRESSURE(Sickness.PRESSURE_SICKNESS);

    private final Sickness dose;

    Resist() { this(null); }

    Resist(Sickness dose) { this.dose = dose; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<Resist> byId(String id) { return Arrays.stream(values()).filter(r -> r.id().equals(id)).findFirst(); }

    /** Whether its place doses whoever stays in it with a sickness. */
    public boolean dosed() { return dose != null; }

    /** What resists a sickness's dose, if anything does. */
    public static Optional<Resist> against(Sickness s) { return Arrays.stream(values()).filter(r -> r.dose == s).findFirst(); }
}
