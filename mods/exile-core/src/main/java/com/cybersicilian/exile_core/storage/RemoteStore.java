package com.cybersicilian.exile_core.storage;

import javax.annotation.Nullable;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A block entity whose storage is somewhere else (design bible: Storage): what it holds counts as stored where it
 * stands. {@link StockpileService} reads it like any item container in the box, so crafting from nearby, the nearby
 * storage panel, town economies and anything else on {@code StockpileAccess} see through it. The first is the factory
 * building's controller, whose interior lives in the factory dimension ({@code multiblock.factory}).
 *
 * <p>The handler may hold blocks as well as items (it is not items-only), since what is behind it keeps its own rules.
 */
public interface RemoteStore {
    /** What this block's far storage holds, as item slots; null while it is not connected (unformed, unloaded). */
    @Nullable
    IItemHandler remoteStore();
}
