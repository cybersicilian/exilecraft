package com.cybersicilian.exile.compat.aether;

/**
 * What {@link SunSpiritFight} reads and sets on the Aether's Sun Spirit, which we can't compile against (#733). The
 * mixin on the Spirit implements it by forwarding to the jar's own accessors.
 */
public interface SunSpiritBody {
    /** Whether its boss fight runs (the jar's {@code isBossFight}). */
    boolean exile_compat$fighting();

    /** Whether it lies frozen, the only time it can be hurt (the jar's {@code isFrozen}). */
    boolean exile_compat$frozen();

    /** Ticks it stays frozen from now (the jar counts them down and thaws it at zero). */
    void exile_compat$freezeFor(int ticks);
}
