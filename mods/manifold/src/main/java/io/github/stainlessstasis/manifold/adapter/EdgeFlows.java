package io.github.stainlessstasis.manifold.adapter;

import net.minecraft.resources.ResourceLocation;

/**
 * Told when something really crosses an edge (never on a simulated call), so the engine counts a foreign machine's
 * rates without polling it (#1144). The container's item handler and the grid interface's FE store call it.
 */
@FunctionalInterface
public interface EdgeFlows {
    EdgeFlows NONE = (resource, amount, intoEngine) -> {};

    /** {@code amount} of {@code resource} (items, or FE for {@link Flow#FE}) crossed; {@code intoEngine} or out of it. */
    void crossed(ResourceLocation resource, double amount, boolean intoEngine);
}
