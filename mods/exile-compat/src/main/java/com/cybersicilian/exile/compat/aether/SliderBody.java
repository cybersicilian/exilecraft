package com.cybersicilian.exile.compat.aether;

/**
 * What {@link SliderFight} reads and sets on the Aether's Slider, which we can't compile against (#732). The mixin on
 * the Slider implements it by forwarding to the jar's own accessors.
 */
public interface SliderBody {
    /** Ticks until the jar's move goal may start its next slide. */
    int exile_compat$moveDelay();

    void exile_compat$setMoveDelay(int ticks);

    /** Whether its boss fight runs (the jar's {@code isBossFight}). */
    boolean exile_compat$fighting();
}
