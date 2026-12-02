package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Reads the world's map as the lands its history runs on (#1421). Exile Wilderness installs its regions. */
public interface LandSurveyor {
    /** The whole map's lands, read off the server's thread; empty when the world has no named regions. */
    Optional<CompletableFuture<LandSurvey>> survey(MinecraftServer server);

    /** The region at a place, as {@code Land.regionKey} has it. */
    Optional<String> regionAt(ServerLevel level, BlockPos at);

    LandSurveyor NONE = new LandSurveyor() {
        @Override
        public Optional<CompletableFuture<LandSurvey>> survey(MinecraftServer server) {
            return Optional.empty();
        }

        @Override
        public Optional<String> regionAt(ServerLevel level, BlockPos at) {
            return Optional.empty();
        }
    };
}
