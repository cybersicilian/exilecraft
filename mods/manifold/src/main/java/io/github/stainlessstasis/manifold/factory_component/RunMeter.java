package io.github.stainlessstasis.manifold.factory_component;

import net.minecraft.resources.ResourceLocation;

/**
 * Told how long a component of a given kind ran, after the fact: a machine when a craft completes, a producer when an
 * item is made, a generator when a fuel item burns out. Counting finished work, not ticks, keeps the total right
 * however the engine's clock steps (live ticks or measured steps). The network installs one per component.
 */
@FunctionalInterface
public interface RunMeter {
    RunMeter NONE = (kind, ticks) -> {};

    void ran(ResourceLocation kind, long ticks);
}
