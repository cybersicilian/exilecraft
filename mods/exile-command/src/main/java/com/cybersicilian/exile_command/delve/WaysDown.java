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
 * under the Foundry (Exile Frontier). Others join by {@link #register}. Thanok's lift registers when the Mines are
 * built (#2267); the Rising's hatch when its crossing is (#1576).
 */
public final class WaysDown {
    /** One way down: what kind it is ({@code exile_command.way.<kind>} names it) and where it opens. */
    public record Way(String kind, ResourceLocation dimension, BlockPos at) {
        public Component name() {
            return Component.translatable("exile_command.way." + kind);
        }

        /** Blocks across the ground from {@code from} (height left out: the way is dug down to). */
        public double across(BlockPos from) {
            return Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ());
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

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>(List.of(WaysDown::floor, WaysDown::placed));

    private WaysDown() {
    }

    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** The nearest way down any source knows from {@code from}, across the ground; empty when none does. */
    public static Optional<Way> nearest(ServerLevel level, BlockPos from) {
        List<Way> all = new ArrayList<>();
        for (Source s : SOURCES) all.addAll(s.near(level, from));
        return nearest(all, level.dimension().location(), from);
    }

    /** The nearest of {@code ways} in {@code dimension}. */
    static Optional<Way> nearest(List<Way> ways, ResourceLocation dimension, BlockPos from) {
        return ways.stream().filter(w -> w.dimension().equals(dimension)).min(Comparator.comparingDouble(w -> w.across(from)));
    }

    /** The ways other mods placed and told Exile Core of (#2764). */
    static List<Way> placed(ServerLevel level, BlockPos from) {
        return Descents.near(level, from).stream().map(d -> new Way(d.kind(), d.dimension(), d.at())).toList();
    }

    /** A seamed floor straight under {@code from}, where the layer's floor opens onto the one below. */
    static List<Way> floor(ServerLevel level, BlockPos from) {
        ResourceLocation dim = level.dimension().location();
        String below = FLOORS.get(dim.toString());
        if (below == null) return List.of();
        return List.of(new Way(below, dim, new BlockPos(from.getX(), level.getMinBuildHeight() + SEAM_ROWS, from.getZ())));
    }
}
