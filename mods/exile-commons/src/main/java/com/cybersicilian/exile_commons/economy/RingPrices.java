package com.cybersicilian.exile_commons.economy;

import java.util.Map;

/**
 * Town prices by the globe ring the town stands in (Ian's Q6, 2026-12-16): Wake 1, Settling 1.5, Frontier 3,
 * Hardlands 8, Outlands 20. Money found and earned grows ring on ring (chests, mob beads), so a flat price would turn
 * a Frontier purse into a Wake fortune; the factor keeps what a town asks in step with what its country pays. It
 * multiplies on top of the server's price level ({@link PriceLevel}), in buying and selling alike. Ring names are
 * Exile Wilderness's ({@code ExileServices.ring}); a town with no ring (another layer, no ring layout) and the rings
 * past the Outlands ({@code default}, {@code beyond}) take the nearest step on the ladder.
 */
public final class RingPrices {
    private static final Map<String, Double> FACTOR = Map.of(
            "wake", 1.0, "settling", 1.5, "frontier", 3.0, "hardlands", 8.0, "outlands", 20.0,
            "default", 20.0, "beyond", 20.0);

    private RingPrices() {
    }

    /** The price level at a place: the server's ({@link Market#priceLevel}) times the factor of the ring it is in. */
    public static double levelAt(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at) {
        return Market.priceLevel() * factor(com.cybersicilian.exile_core.api.ExileServices.ring(level, at));
    }

    /** The factor for a ring by name; 1 for no ring or a name the ladder does not know. */
    public static double factor(String ring) {
        Double f = ring == null ? null : FACTOR.get(ring);
        return f == null ? 1.0 : f;
    }
}
