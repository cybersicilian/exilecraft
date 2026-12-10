package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Reads the world's map as the lands its history runs on (#1421). Exile Wilderness installs its regions. */
public interface LandSurveyor {
    /**
     * Hears how far a survey has gone, in two parts: first the map's sweep (places whose region is found), then the lands
     * (regions read). Called on the survey's own threads, in any order: keep the most heard.
     */
    interface Progress {
        Progress NONE = new Progress() {
            @Override
            public void found(int done, int total) {
            }

            @Override
            public void read(int done, int total) {
            }
        };

        /** The sweep: places whose region is found, of how many. */
        void found(int done, int total);

        /** The lands: regions read, of how many. */
        void read(int done, int total);
    }

    /** The whole map's lands, read off the server's thread; empty when the world has no named regions. */
    Optional<CompletableFuture<LandSurvey>> survey(MinecraftServer server, Progress progress);

    /** The region at a place, as {@code Land.regionKey} has it. */
    Optional<String> regionAt(ServerLevel level, BlockPos at);

    /** The name of the mapped landmark a place lies in (the Chronicle's place name before its region, #157); empty if none. */
    default Optional<String> landmarkAt(ServerLevel level, BlockPos at) {
        return Optional.empty();
    }

    LandSurveyor NONE = new LandSurveyor() {
        @Override
        public Optional<CompletableFuture<LandSurvey>> survey(MinecraftServer server, Progress progress) {
            return Optional.empty();
        }

        @Override
        public Optional<String> regionAt(ServerLevel level, BlockPos at) {
            return Optional.empty();
        }
    };
}
