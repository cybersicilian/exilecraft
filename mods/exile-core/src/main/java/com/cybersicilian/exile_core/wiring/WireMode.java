package com.cybersicilian.exile_core.wiring;

import java.util.Locale;

/**
 * How one colour's wire meets one side of its tile. Toward a block: {@link #INSERT} gives the block energy,
 * {@link #EXTRACT} takes energy from it, {@link #BOTH} does either, {@link #OFF} leaves the block alone. Toward another
 * wire only on and off matter: {@code OFF} on either end parts the two tiles (it splits a network).
 */
public enum WireMode {
    BOTH, INSERT, EXTRACT, OFF;

    /** The wire gives energy to the block on this side. */
    public boolean inserts() { return this == BOTH || this == INSERT; }

    /** The wire takes energy from the block on this side. */
    public boolean extracts() { return this == BOTH || this == EXTRACT; }

    /** The next mode a wrench click on a block connection gives. */
    public WireMode next() { return values()[(ordinal() + 1) % values().length]; }

    /** The next mode on a wire-to-wire arm: only on and off. */
    public WireMode toggled() { return this == OFF ? BOTH : OFF; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    static WireMode of(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : BOTH;
    }
}
