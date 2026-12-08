package com.cybersicilian.exile_command.delve;

import com.cybersicilian.exile_core.world.structure.Descents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * The ways down a cavern town's guide knows (#2663, docs/cavern-towns.md § Delve; docs/globe.md § Going down): a seam
 * to dig through a layer's floor, a burrow, Thanok's lift, the Nether's roof. Each comes from a {@link Source}; the
 * guide sells a route slip ({@link RouteSlip}) to the nearest one. Built in: {@link #FLOORS}, the layers whose floor is
 * seam rock opening onto the layer below, so the way down from a town there is straight under it. Ways placed by other
 * mods come through Exile Core's {@link Descents} (#2764): the Outlands' burrows (Exile Wilderness) and the Descent
 * under the Foundry (Exile Frontier), and the ways marked once when built or opened through Core's {@code KnownWays}
 * (#2772): Thanok's lift when the Mines generate (#2267), the Rising's hatch once it opens from above (#1576). Others
 * join by {@link #register}: a hub's lift (#2757).
 *
 * <p>The guide sells the way that costs least to reach ({@link Way#cost}, #2779): the walk across the ground plus
 * {@link #DIG_COST} for each block a way leaves you to dig down by hand ({@link Way#dig}). A made way (a lift, a burrow,
 * a stair) digs nothing; a bare floor seam under a town digs the whole drop, so a hub's lift 20 blocks off beats the
 * seam 120 blocks under the hall, and the seam still wins where nothing is made.
 */
public final class WaysDown {
    /**
     * One way down: what kind it is ({@code exile_command.way.<kind>} names it), where it opens, and how many blocks it
     * leaves you to dig down by hand to reach it ({@code 0} for a made way).
     */
    public record Way(String kind, ResourceLocation dimension, BlockPos at, int dig) {
        /** A made way: nothing to dig. */
        public Way(String kind, ResourceLocation dimension, BlockPos at) {
            this(kind, dimension, at, 0);
        }

        public Component name() {
            return Component.translatable("exile_command.way." + kind);
        }

        /** Blocks across the ground from {@code from} (height left out: the way is dug down to). */
        public double across(BlockPos from) {
            return Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ());
        }

        /** What reaching it from {@code from} costs, in blocks walked: the walk plus {@link #DIG_COST} a block dug. */
        public double cost(BlockPos from) {
            return across(from) + DIG_COST * Math.max(0, dig);
        }
    }

    /** Where some ways down are, near {@code from} in {@code level}. */
    @FunctionalInterface
    public interface Source {
        List<Way> near(ServerLevel level, BlockPos from);
    }

    /**
     * Layers whose floor is seam rock opening onto another layer (docs/globe.md § Plain teleports, Seams), and what lies
     * under it: the hive's floor onto the Undergarden's roof, the Undergarden's onto the Nether's roof, the Nether's onto
     * the Core's roof. The overworld's floor is bedrock: it meets the deep only at the poles and the burrows.
     */
    static final Map<String, String> FLOORS = Map.of(
            "minetorio:biter_dimension", "undergarden_roof",
            "undergarden:undergarden", "nether_roof",
            "minecraft:the_nether", "core_roof");
    /** Rows of a seamed floor over the layer's bottom: the way is dug through these (LayerSeamFeature's six). */
    static final int SEAM_ROWS = 6;
    /**
     * Blocks of walking one block dug down by hand is worth (#2779): a stair down cuts two blocks and steps one forward
     * for each block of drop, at a pick's pace, so about four times a block walked.
     */
    static final double DIG_COST = 4;

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>(List.of(WaysDown::floor, WaysDown::placed));

    private WaysDown() {
    }

    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** The way down any source knows that costs least to reach from {@code from} ({@link Way#cost}); empty when none does. */
    public static Optional<Way> nearest(ServerLevel level, BlockPos from) {
        List<Way> all = new ArrayList<>();
        for (Source s : SOURCES) all.addAll(s.near(level, from));
        return nearest(all, level.dimension().location(), from);
    }

    /** The cheapest of {@code ways} in {@code dimension} to reach from {@code from}. */
    static Optional<Way> nearest(List<Way> ways, ResourceLocation dimension, BlockPos from) {
        return ways.stream().filter(w -> w.dimension().equals(dimension)).min(Comparator.comparingDouble(w -> w.cost(from)));
    }

    /** The ways other mods placed and told Exile Core of (#2764). */
    static List<Way> placed(ServerLevel level, BlockPos from) {
        return Descents.near(level, from).stream().map(d -> new Way(d.kind(), d.dimension(), d.at())).toList();
    }

    /**
     * A seamed floor straight under {@code from}, where the layer's floor opens onto the one below; the whole drop to it
     * is dug by hand.
     */
    static List<Way> floor(ServerLevel level, BlockPos from) {
        ResourceLocation dim = level.dimension().location();
        String below = FLOORS.get(dim.toString());
        if (below == null) return List.of();
        int y = level.getMinBuildHeight() + SEAM_ROWS;
        return List.of(new Way(below, dim, new BlockPos(from.getX(), y, from.getZ()), Math.max(0, from.getY() - y)));
    }
}
