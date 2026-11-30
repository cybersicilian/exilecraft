package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_core.work.Workables;
import net.minecraft.world.level.block.Blocks;

/**
 * The vanilla-block stations as {@link com.cybersicilian.exile_core.work.Workable}s, so a townsperson set to one
 * works it from its crates (docs/station-work.md, #692). They have no block entity, so they register by block.
 */
public final class Worktops {
    private Worktops() {
    }

    public static void register() {
        Workables.register(() -> Blocks.GRINDSTONE, Grindstone.WORK);
        Workables.register(() -> Blocks.FLETCHING_TABLE, FletchingTable.WORK);
    }
}
