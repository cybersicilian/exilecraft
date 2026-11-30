package com.cybersicilian.exile_core.compat.resonance;

import com.cybersicilian.exile.rules.units.ResonanceUnit;

/**
 * A vessel that keeps Resonance in its own mod's unit: a Botania mana pool, an Ars Source jar, Neo Vitae's altar. Each
 * mod's adapter is one small implementation; {@link ResonanceFluidHandler} turns any of them into a Liquid Resonance
 * face for Create pipes (#384).
 */
public interface ResonanceStore {
    ResonanceUnit unit();

    /** What the vessel holds now, in {@link #unit()}. */
    long stored();

    /** What it can hold, in {@link #unit()}. */
    long capacity();

    /**
     * Adds {@code amount} of {@link #unit()}, or takes it away when negative. Callers stay within stored, capacity,
     * {@link #maxIn()} and {@link #maxOut()}, so the vessel takes all of it.
     */
    void add(long amount);

    /** The most one fill may add, in {@link #unit()}: a vessel with a per-transfer limit says so here. */
    default long maxIn() {
        return Long.MAX_VALUE;
    }

    /** The most one drain may take, in {@link #unit()}. */
    default long maxOut() {
        return Long.MAX_VALUE;
    }
}
