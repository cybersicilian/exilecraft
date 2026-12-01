package io.github.stainlessstasis.manifold.adapter;

import net.minecraft.resources.ResourceLocation;

/**
 * The engine's side of an edge as an adapted line replays against it (#1144, #1272): a container's slots (items), its
 * tank (mB) or a grid interface's store (FE, which ignores the id). Read and written directly, never through the
 * edge's capability, so the capability's rate limit and crossing count stay the foreign mod's. Amounts of matter
 * ({@link Flow.Kind#matter}) are whole.
 */
public interface EdgeStore {
    double available(ResourceLocation resource);

    double room(ResourceLocation resource);

    void withdraw(ResourceLocation resource, double amount);

    void deposit(ResourceLocation resource, double amount);
}
