package com.jamming_dino.jd_resource_nodes.api;

import com.jamming_dino.jd_resource_nodes.NodeActivationState;
import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.block.ResourceNodeBlock;
import com.jamming_dino.jd_resource_nodes.block.entity.ResourceNodeBlockEntity;
import com.jamming_dino.jd_resource_nodes.strain.NodeStrain;
import com.jamming_dino.jd_resource_nodes.strain.Purity;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The open way to read and remediate a node's strain, for any system (Ian, 2026-11-30: "solutions to problems
 * shouldn't be specific, but allow creativity"). A magic ritual, a fertilizer, a Create contraption or a machine calls
 * {@link #relieve} with relief in harvests of strain; the node pressurizer is only the first caller, turning FE into
 * relief with {@link NodeStrain#reliefFromPower}. Gates belong to the caller (the pressurizer's Act 7 recipe and
 * skill), never to this API. Server side only; on the client every read is empty. Friendsgiving fork (FORK.md, change 3).
 */
public final class NodeStrainAccess {
    private NodeStrainAccess() {}

    /** Whether the block at {@code pos} is a resource node (ready, refilling or spent). */
    public static boolean isNode(Level level, BlockPos pos) {
        return node(level, pos) != null;
    }

    /** The node's strain in harvests, or empty when there is no node there. */
    public static OptionalDouble strain(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node == null ? OptionalDouble.empty() : OptionalDouble.of(node.getStrain());
    }

    /** Harvests the node holds from fresh (its purity's reserve), or 0 when there is no node there. */
    public static int reserve(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node == null ? 0 : ResourceNodesConfig.strain().reserve(node.purity());
    }

    /** Whether the node is spent (stays its base block until relief takes strain below its reserve). */
    public static boolean isSpent(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node != null && node.isSpent();
    }

    /**
     * Takes up to {@code relief} harvests of strain off the node at {@code pos}. Returns the strain actually removed
     * (0 when there is no node, no strain, or the relief is not positive), so a caller can charge only for what it did.
     */
    public static double relieve(Level level, BlockPos pos, double relief) {
        ResourceNodeBlockEntity node = node(level, pos);
        return node == null ? 0 : node.relieve(relief);
    }

    /**
     * A node as a harvester that does not break it sees it: what it yields, its purity and its strain. Empty when
     * there is no node at {@code pos} or the node is disabled. With {@link #rule()} and {@link #baseRefillTicks()} a
     * caller can run the node's rule itself while the node is unloaded (Satiscraftory's miner on the factory engine).
     * Friendsgiving fork (FORK.md, change 6), with {@link #addStrain}, {@link #isNodeBlock} and {@link #baseRefillTicks}.
     */
    public record NodeView(ResourceLocation item, Purity purity, double strain) {}

    public static Optional<NodeView> view(Level level, BlockPos pos) {
        ResourceNodeBlockEntity node = node(level, pos);
        if (node == null || !(node.getBlockState().getBlock() instanceof ResourceNodeBlock block)) return Optional.empty();
        if (!NodeActivationState.isNodeEnabled(level, block)) return Optional.empty();
        return Optional.of(new NodeView(block.getOutputItemId(), node.purity(), node.getStrain()));
    }

    /**
     * Strains the node by {@code harvests} (fractions allowed) that a harvester made without breaking it, such as a
     * simulated miner that ran while the node was unloaded. A node this spends turns to its base block and stays
     * spent, as after a hand harvest. Returns the strain added (0 when there is no node or {@code harvests} is not
     * positive). Gates and rates belong to the caller.
     */
    public static double addStrain(Level level, BlockPos pos, double harvests) {
        ResourceNodeBlockEntity node = node(level, pos);
        if (node == null || harvests <= 0) return 0;
        node.setStrain(node.getStrain() + harvests);
        BlockState state = node.getBlockState();
        if (node.isSpent() && !state.getValue(ResourceNodeBlock.REGENERATING)) {
            level.setBlockAndUpdate(pos, state.setValue(ResourceNodeBlock.REGENERATING, true));
            node.activate(0);
        }
        return harvests;
    }

    /** Whether {@code state} is a resource node block (ready or refilling); either side, no block entity needed. */
    public static boolean isNodeBlock(BlockState state) {
        return state.getBlock() instanceof ResourceNodeBlock;
    }

    /** A fresh node's refill time in ticks (the config's {@code regeneration_ticks}). */
    public static int baseRefillTicks() {
        return ResourceNodesConfig.getRegenerateTicks();
    }

    /** The strain rule and its numbers, for callers that price their own relief. */
    public static NodeStrain rule() {
        return ResourceNodesConfig.strain();
    }

    private static ResourceNodeBlockEntity node(Level level, BlockPos pos) {
        if (level == null || level.isClientSide || !level.isLoaded(pos)) return null;
        return level.getBlockEntity(pos) instanceof ResourceNodeBlockEntity node ? node : null;
    }
}
