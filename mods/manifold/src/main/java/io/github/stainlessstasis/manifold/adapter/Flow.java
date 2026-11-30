package io.github.stainlessstasis.manifold.adapter;

import io.github.stainlessstasis.manifold.Manifold;
import net.minecraft.resources.ResourceLocation;

/**
 * One thing crossing one of the engine's edges, one way (#1144): an item id, or {@link #FE} for energy at the grid
 * interface. {@code intoEngine} is the foreign line giving; otherwise the line is taking.
 */
public record Flow(ResourceLocation resource, boolean intoEngine) {
    /** Energy, counted in FE. Not an item: no item has this id. */
    public static final ResourceLocation FE = Manifold.id("fe");

    public boolean isEnergy() {
        return FE.equals(resource);
    }
}
