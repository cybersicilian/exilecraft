package com.cybersicilian.exile_core.mixin.world;

import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes {@link ServerChunkCache}'s {@link DistanceManager} for GameTest chunk-tick diagnostics (#3092). */
@Mixin(ServerChunkCache.class)
public interface ServerChunkCacheDistanceAccess {
    @Accessor("distanceManager")
    DistanceManager exile$distanceManager();
}
