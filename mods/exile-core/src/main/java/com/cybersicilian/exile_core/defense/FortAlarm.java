package com.cybersicilian.exile_core.defense;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** A lookout has spotted an invasion. Town management owns muster and cooldown. */
public final class FortAlarm extends Event {
    public final ServerLevel level;
    public final BlockPos bell;

    FortAlarm(ServerLevel level, BlockPos bell) {
        this.level=level;
        this.bell=bell.immutable();
    }
}
