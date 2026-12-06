package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_core.storage.StorageRegistry;
import com.cybersicilian.exile_core.work.Workables;

/**
 * Stations without a block entity of their own, as {@link com.cybersicilian.exile_core.work.Workable}s, so a
 * townsperson set to one works it from its crates (docs/station-work.md, #692). They register by block. The fletcher
 * works the arrow rack (#2415; the vanilla fletching table and grindstone are cut, salvage is {@link Salvage} on a bench).
 */
public final class Worktops {
    private Worktops() {
    }

    public static void register() {
        Workables.register(() -> StorageRegistry.ARROW_RACK.get(), Fletching.WORK);
    }
}
