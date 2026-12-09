package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_core.world.structure.Descents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The overworld's burrows as ways down (#2764): Exile Core's {@link Descents} hears of each known burrow
 * ({@link BurrowIndex}) within {@link #KNOWN} blocks, kind {@value #KIND}, at the spot on its rim beside the hole. Only
 * loaded where Exile Core is.
 */
final class BurrowWays {
    static final String KIND = "burrow";
    /** How far a guide knows the burrows: about the Outlands' width, so one town's guide knows its own country's. */
    static final double KNOWN = 3000;

    private BurrowWays() {
    }

    static void register() {
        Descents.register(BurrowWays::near);
    }

    static List<Descents.Way> near(ServerLevel level, BlockPos from) {
        if (!level.dimension().equals(Level.OVERWORLD)) return List.of();
        return BurrowIndex.within(level.getServer(), from, KNOWN).stream()
                .map(top -> new Descents.Way(KIND, Level.OVERWORLD.location(), Burrows.rim(top))).toList();
    }
}
