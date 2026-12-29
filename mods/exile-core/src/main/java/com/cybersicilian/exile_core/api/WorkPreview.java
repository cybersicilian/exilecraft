package com.cybersicilian.exile_core.api;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A block entity's already synced output, for the client look-at panel. */
public interface WorkPreview {
    /** The same stack the work surface shows, empty until a target is selected. */
    ItemStack target();

    /** Distinguishes patterns that share a finished part. */
    default Component patternName() {
        return Component.empty();
    }
}
