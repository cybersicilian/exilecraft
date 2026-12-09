package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Route;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The road network players travel (Via Romana since 1 Dec 2026): where charted roads run, and how a road the towns
 * built gets charted onto it. {@link RoadWorks} talks to this, never to the mod, so Commons runs without it (towns
 * still lay roads and travelers still walk them; nothing is charted). {@code compat/ViaRomanaRoads} installs the real one.
 */
public interface RoadNetwork {
    /** One end of a road: the town's name and the signpost by the road's first point. */
    record End(String name, BlockPos signpost) {
    }

    /**
     * A charted road joining a point within {@code reach} blocks of {@code a} to one within reach of {@code b}, as a
     * route walked from a's end; empty when none does.
     */
    Optional<Route> chartedBetween(ServerLevel level, BlockPos a, BlockPos b, int reach);

    /** Charts a road through these points (ground level, walking order) with a linked signpost at each end. */
    void chart(ServerLevel level, List<BlockPos> points, End from, End to);

    /**
     * Whether this ground lies on a charted road: within a road's half-width of a charted segment, in the horizontal.
     * Worn ground there holds its wear (exile_compat {@code trmt.ChartedRoadHoldsMixin}, #2887).
     */
    default boolean charted(ServerLevel level, BlockPos pos) {
        return false;
    }

    /** No network: nothing is charted and nothing is found. */
    RoadNetwork NONE = new RoadNetwork() {
        @Override
        public Optional<Route> chartedBetween(ServerLevel level, BlockPos a, BlockPos b, int reach) {
            return Optional.empty();
        }

        @Override
        public void chart(ServerLevel level, List<BlockPos> points, End from, End to) {
        }
    };
}
