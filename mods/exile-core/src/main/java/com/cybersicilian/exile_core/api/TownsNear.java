package com.cybersicilian.exile_core.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Whether a town stands near a place, as Core's systems ask it (Bushcraft's wild camp, #3015): Exile Commons keeps the
 * towns and installs the live answer ({@link ExileServices#installTownsNear}). Without Commons there are no towns.
 */
@FunctionalInterface
public interface TownsNear {
    TownsNear NONE = (level, at, blocks) -> false;

    /** True when some town's ground lies within {@code blocks} blocks of {@code at} in {@code level}. */
    boolean within(ServerLevel level, BlockPos at, int blocks);
}
